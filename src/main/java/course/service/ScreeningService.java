package course.service;

import course.domain.Screening;
import course.domain.validators.ValidationException;
import course.lib.event.EntityChangeEventType;
import course.repository.ScreeningRepository;
import course.lib.event.EntityChangeEvent;
import course.lib.observer.ObservableImpl;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Screening operations (ticket sales); after each sale the observers
 * (all the cashier windows and the reports window) are notified.
 */
public class ScreeningService extends ObservableImpl<EntityChangeEvent<Screening>> {
    private final ScreeningRepository repository;

    /**
     *
     * @param repository - the screening repository
     */
    public ScreeningService(ScreeningRepository repository) {
        this.repository = repository;
    }

    /**
     * @return the screenings that have not started yet, in chronological order
     */
    public List<Screening> getUpcoming() {
        return repository.findFrom(LocalDateTime.now());
    }

    /**
     * Sells tickets for a screening and notifies the observers with an UPDATE event.
     * The observers can check isSoldOut() on the screening from the event.
     *
     * @param screeningId - the id of the screening
     * @param tickets     - the number of tickets, must be positive
     * @return the screening after the sale
     * @throws ValidationException      if tickets is not positive or there are not enough free seats
     * @throws IllegalArgumentException if there is no screening with the given id
     */
    public Screening sellTickets(Long screeningId, int tickets) {
        if (tickets <= 0)
            throw new ValidationException("Numarul de bilete trebuie sa fie pozitiv");
        // citim din nou din baza de date: alt casier poate sa fi vandut locuri intre timp
        Screening screening = repository.findOne(screeningId)
                .orElseThrow(() -> new IllegalArgumentException("Nu exista proiectia cu id-ul " + screeningId));
        if (tickets > screening.getFreeSeats())
            throw new ValidationException("Mai sunt doar " + screening.getFreeSeats() + " locuri libere");

        // TODO(S11) 1: scadeti biletele vandute din locurile libere ale proiectiei si salvati proiectia in repository
        screening.setFreeSeats(screening.getFreeSeats() - tickets);
        Optional<Screening> updateReserved =  repository.update(screening);
        if(updateReserved.isPresent())
            throw new ValidationException("There was an error!");
        // TODO(S11) 2: notificati observatorii ca proiectia s-a modificat (EntityChangeEvent de tip UPDATE, cu proiectia)
        notifyObservers(new EntityChangeEvent<>(EntityChangeEventType.UPDATE, screening));
        return screening;
    }
}
