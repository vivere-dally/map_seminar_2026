package course.service;

import course.domain.Movie;
import course.domain.Screening;
import course.dto.report.DirectorIncome;
import course.dto.report.HallOccupancy;
import course.dto.report.MonthCount;
import course.dto.report.MovieTickets;
import course.repository.ScreeningRepository;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * The reports on screenings, computed with streams; the results are records, not maps.
 * Each report reads the data again, so it always shows the current state.
 * The reports read the screenings with streamOk(), page by page, never the whole table at once.
 */
public class ReportService {
    private final ScreeningRepository repository;

    /**
     *
     * @param repository - the screening repository
     */
    public ReportService(ScreeningRepository repository) {
        this.repository = repository;
    }

    /**
     * R1: the screenings in a period (filtered in SQL).
     *
     * @param from - the start of the period, must not be null
     * @param to   - the end of the period, must not be null
     * @return the screenings in the period, in chronological order
     * @throws IllegalArgumentException if from or to is null, or from is after to
     */
    public List<Screening> screeningsBetween(LocalDateTime from, LocalDateTime to) {
        if (from == null || to == null || from.isAfter(to))
            throw new IllegalArgumentException("Perioada invalida");
        return repository.findBetween(from, to);
    }

    /**
     * R2: the movies with the most tickets sold; equal values are ordered by title.
     *
     * @param n - how many movies, must be positive
     * @return at most n movies, in descending order of the tickets sold
     * @throws IllegalArgumentException if n is not positive
     */
    public List<MovieTickets> topMovies(int n) {
        if (n <= 0)
            throw new IllegalArgumentException("n trebuie sa fie pozitiv");
        // TODO(S11) 5: grupati proiectiile din repository.streamOk() dupa film, cu suma biletelor vandute (groupingBy + summingInt),
        //  transformati fiecare intrare in MovieTickets, sortati descrescator dupa bilete (apoi dupa titlu)
        //  si pastrati primele n
        return repository.streamOk()
                .collect(Collectors.groupingBy(
                        Screening::getMovie,
                        Collectors.summingInt(Screening::getSoldTickets))
                )
                .entrySet()
                .stream()
                .map(e -> new MovieTickets(e.getKey(), e.getValue()))
                .sorted(Comparator.comparingInt(MovieTickets::tickets).reversed()
                        .thenComparing(e -> e.movie().getTitle())
                )
                .limit(n)
                .toList();
    }

    /**
     * R3: the income (price x tickets sold) per director, through screening -> movie -> director.
     *
     * @return the directors, in descending order of the income
     */
    public List<DirectorIncome> incomeByDirector() {
        // TODO(S11) 6: grupati proiectiile dupa regizorul filmului, cu suma pret * bilete vandute
        //  (groupingBy + summingDouble), transformati fiecare intrare in DirectorIncome
        //  si sortati descrescator dupa incasari
        return repository.streamOk()
                .collect(Collectors.groupingBy(
                        e -> e.getMovie().getDirector(),
                        Collectors.summingDouble(e -> e.getPrice() * e.getSoldTickets())))
                .entrySet()
                .stream()
                .map(e -> new DirectorIncome(e.getKey(), e.getValue()))
                .sorted(Comparator.comparingDouble(DirectorIncome::income).reversed())
                .toList();
    }

    /**
     * R4: the tickets sold and the seats offered in each hall (for a PieChart).
     *
     * @return the halls, ordered by name
     */
    public List<HallOccupancy> occupancyByHall() {
        Map<String, List<Screening>> byHall = repository.streamOk()
                .collect(Collectors.groupingBy(Screening::getHall, TreeMap::new, Collectors.toList()));
        return byHall.entrySet().stream()
                .map(e -> new HallOccupancy(e.getKey(),
                        e.getValue().stream().mapToInt(Screening::getSoldTickets).sum(),
                        e.getValue().stream().mapToInt(Screening::getCapacity).sum()))
                .toList();
    }

    /**
     * R4: the number of screenings in each month (for a BarChart).
     *
     * @return the months in chronological order (TreeMap keeps the keys sorted)
     */
    public List<MonthCount> screeningsPerMonth() {
        // TODO(S11) 7: grupati proiectiile dupa YearMonth intr-un TreeMap (lunile raman in ordine), numarandu-le
        //  (counting), apoi transformati fiecare intrare in MonthCount. Indiciu: occupancyByHall()
        return repository.streamOk()
                .collect(Collectors.groupingBy(
                        e -> YearMonth.from(e.getDateTime()),
                        TreeMap::new,
                        Collectors.counting()))
                .entrySet()
                .stream()
                .map(e -> new MonthCount(e.getKey(),e.getValue()))
                .toList();
    }
}
