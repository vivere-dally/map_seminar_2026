package course;

import course.controller.CashierController;
import course.controller.MovieController;
import course.controller.ReportsController;
import course.domain.Movie;
import course.domain.MovieSortField;
import course.domain.validators.MovieValidator;
import course.repository.PagingRepository;
import course.repository.Repository;
import course.repository.ScreeningRepository;
import course.repository.factory.RepositoryFactory;
import course.service.MovieService;
import course.service.ReportService;
import course.service.ScreeningService;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.stage.Stage;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Seminar 9: interfata grafica JavaFX pentru filmele din baza de date cinema.
 * Seminar 11: ferestrele de casa si fereastra de rapoarte, sincronizate prin Observer.
 * Seminar 12: vanzarile ruleaza asincron, pe executorul aplicatiei.
 */
public class MovieApp extends Application {
    private static final int CASHIERS = 2;

    // TODO(S12) 2: creati UN SINGUR executor pentru toata aplicatia, un fixed thread pool cu 2 thread-uri
    //  (Executors.newFixedThreadPool). Toate vanzarile ruleaza pe thread-urile lui - nu un Thread nou la fiecare vanzare.
    private final ExecutorService executor = Executors.newFixedThreadPool(2);

    @Override
    public void start(Stage stage) throws IOException {
        RepositoryFactory factory = new RepositoryFactory(loadProperties());
        MovieService movieService = new MovieService(createMovieRepository(factory));
        ScreeningRepository screeningRepository = factory.createScreeningRepository();
        // un singur service pentru toate casele: toate observa acelasi obiect
        ScreeningService screeningService = new ScreeningService(screeningRepository, executor);
        ReportService reportService = new ReportService(screeningRepository);

        FXMLLoader loader = new FXMLLoader(MovieApp.class.getResource("movie-view.fxml"));
        stage.setScene(new Scene(loader.load()));
        MovieController controller = loader.getController();
        controller.setService(movieService);
        stage.setTitle("Cinema");
        stage.getIcons().add(new Image(MovieApp.class.getResourceAsStream("cinema-logo.png")));
        stage.setOnHidden(e -> Platform.exit());   // inchiderea ferestrei principale inchide aplicatia
        stage.show();

        for (int i = 1; i <= CASHIERS; i++)
            openCashierWindow("Cashier " + i, screeningService, stage);
        openReportsWindow(reportService, screeningService, movieService, stage);
    }

    /**
     * Called by JavaFX when the application closes: no new sales; the ones in progress may finish.
     */
    @Override
    public void stop() {
        // TODO(S12) 3: opriti executorul (nu mai accepta vanzari noi, cele in curs se pot termina)
        executor.shutdown();
    }

    private void openCashierWindow(String title, ScreeningService service, Stage owner) throws IOException {
        FXMLLoader loader = new FXMLLoader(MovieApp.class.getResource("cashier-view.fxml"));
        Stage stage = new Stage();
        stage.setScene(new Scene(loader.load()));
        CashierController controller = loader.getController();
        controller.setService(service);
        stage.setOnCloseRequest(e -> controller.dispose());   // dezabonare la inchiderea ferestrei
        stage.setTitle(title);
        stage.getIcons().setAll(owner.getIcons());
        stage.show();
    }

    private void openReportsWindow(ReportService reports, ScreeningService screenings, MovieService movies,
                                   Stage owner) throws IOException {
        FXMLLoader loader = new FXMLLoader(MovieApp.class.getResource("reports-view.fxml"));
        Stage stage = new Stage();
        stage.setScene(new Scene(loader.load()));
        ReportsController controller = loader.getController();
        controller.setServices(reports, screenings, movies);
        stage.setOnCloseRequest(e -> controller.dispose());   // dezabonare de la ambele service-uri
        stage.setTitle("Reports");
        stage.getIcons().setAll(owner.getIcons());
        stage.show();
    }

    /**
     *
     * @return the configuration from config.properties
     * @throws IOException if config.properties cannot be read
     */
    private static Properties loadProperties() throws IOException {
        Properties props = new Properties();
        try (InputStream in = MovieApp.class.getResourceAsStream("/config.properties")) {
            props.load(in);
        }
        return props;
    }

    /**
     *
     * @return the paging movie repository created by the factory
     * @throws IllegalStateException if the configured repository has no pagination
     */
    @SuppressWarnings("unchecked")
    private static PagingRepository<Long, Movie, MovieSortField> createMovieRepository(RepositoryFactory factory) {
        Repository<Long, Movie> repo = factory.createMovieRepository(new MovieValidator());
        // la executie tipurile generice sunt sterse, deci instanceof verifica doar PagingRepository;
        // singurul PagingRepository de filme este MovieDbRepository, sortat dupa MovieSortField
        if (!(repo instanceof PagingRepository<?, ?, ?> pagingRepo))
            throw new IllegalStateException("Paginarea cere repository.type=DATABASE");
        return (PagingRepository<Long, Movie, MovieSortField>) pagingRepo;
    }
}
