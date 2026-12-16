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
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;

/**
 * Screening operations (ticket sales); after each sale the observers
 * (all the cashier windows and the reports window) are notified.
 * Seminar 12: a sale takes 3 seconds and runs asynchronously, on the executor of the application.
 */
public class ScreeningService extends ObservableImpl<EntityChangeEvent<Screening>> {
    private static final long SALE_DURATION_MS = 3000;   // serverul de bilete este lent

    private final ScreeningRepository repository;
    private final ExecutorService executor;

    /**
     *
     * @param repository - the screening repository
     * @param executor   - the threads on which the sales run (one executor for the whole application)
     */
    public ScreeningService(ScreeningRepository repository, ExecutorService executor) {
        this.repository = repository;
        this.executor = executor;
    }

    /**
     * @return the screenings that have not started yet, in chronological order
     */
    public List<Screening> getUpcoming() {
        return repository.findFrom(LocalDateTime.now());
    }

    /**
     * Sells tickets asynchronously: returns immediately, the sale runs on a thread of the executor.
     *
     * @param screeningId - the id of the screening
     * @param tickets     - the number of tickets, must be positive
     * @return a CompletableFuture completed with the screening after the sale, or completed
     * exceptionally with ValidationException / IllegalArgumentException / RepositoryException
     */
    public CompletableFuture<Screening> sellTicketsAsync(Long screeningId, int tickets) {
        // TODO(S12) 4: rulati sellTickets pe un thread al executorului si intoarceti CompletableFuture-ul
        //  (CompletableFuture.supplyAsync(supplier, executor)) - NU creati un Thread nou
        return CompletableFuture.supplyAsync(() -> sellTickets(screeningId, tickets), executor);
    }

    /**
     * Sells tickets synchronously: read - check - wait (slow server) - write - notify.
     * The observers are notified on the thread of the caller; through sellTicketsAsync,
     * that is a thread of the executor, not the JavaFX thread.
     *
     * @param screeningId - the id of the screening
     * @param tickets     - the number of tickets, must be positive
     * @return the screening after the sale
     * @throws ValidationException      if tickets is not positive or there are not enough free seats
     * @throws IllegalArgumentException if there is no screening with the given id
     */
    public synchronized Screening sellTickets(Long screeningId, int tickets) {
        if (tickets <= 0)
            throw new ValidationException("Numarul de bilete trebuie sa fie pozitiv");
        // citire: alt casier poate sa fi vandut locuri intre timp
        Screening screening = repository.findOne(screeningId)
                .orElseThrow(() -> new IllegalArgumentException("Nu exista proiectia cu id-ul " + screeningId));
        // verificare
        if (tickets > screening.getFreeSeats())
            throw new ValidationException("Mai sunt doar " + screening.getFreeSeats() + " locuri libere");
        // TODO(S12) 1: simulati serverul de bilete lent - asteptati SALE_DURATION_MS milisecunde
        //  inainte de salvare (Thread.sleep). Tratati InterruptedException: refaceti flag-ul de intrerupere
        //  (Thread.currentThread().interrupt()) si aruncati o IllegalStateException.
        //  Porniti aplicatia si vindeti: fereastra casei se blocheaza 3 secunde.
        try {
            Thread.sleep(3000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ValidationException("Slow ticket server", e);
        }

        // scriere
        screening.setFreeSeats(screening.getFreeSeats() - tickets);
        Optional<Screening> updateReserved =  repository.update(screening);
        if(updateReserved.isPresent())
            throw new ValidationException("There was an error!");
        notifyObservers(new EntityChangeEvent<>(EntityChangeEventType.UPDATE, screening));
        return screening;
    }
}
