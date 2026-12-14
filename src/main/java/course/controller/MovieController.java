package course.controller;

import course.domain.Movie;
import course.domain.MovieSortField;
import course.lib.Page;
import course.lib.PageRequest;
import course.lib.Sort;
import course.lib.SortDirection;
import course.service.MovieService;
import course.lib.event.EntityChangeEvent;
import course.lib.observer.Observer;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.input.KeyCode;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.IOException;
import java.util.List;

/**
 * The main window. Seminar 11: it observes MovieService, so the table is reloaded
 * only when the service notifies a change (also a change made by this window).
 */
public class MovieController implements Observer<EntityChangeEvent<Movie>> {
    private static final int PAGE_SIZE = 3;

    @FXML private TableView<Movie> movieTable;
    @FXML private TableColumn<Movie, Long> idColumn;
    @FXML private TableColumn<Movie, String> titleColumn;
    @FXML private TableColumn<Movie, String> directorColumn;
    @FXML private TableColumn<Movie, Integer> yearColumn;
    @FXML private TableColumn<Movie, Integer> durationColumn;
    @FXML private Button previousButton;
    @FXML private Button nextButton;
    @FXML private Label pageLabel;
    @FXML private Button updateButton;
    @FXML private Button deleteButton;
    @FXML private ComboBox<MovieSortField> sortFieldBox;
    @FXML private ComboBox<SortDirection> sortDirectionBox;

    private MovieService service;

    private PageRequest pageRequest = new PageRequest(1, PAGE_SIZE);
    private Page<Movie> page = new Page<>(List.of(), 1, pageRequest);

    @FXML
    private void initialize() {
        idColumn.setCellValueFactory(new PropertyValueFactory<>("id"));
        titleColumn.setCellValueFactory(new PropertyValueFactory<>("title"));
        directorColumn.setCellValueFactory(new PropertyValueFactory<>("director"));
        yearColumn.setCellValueFactory(new PropertyValueFactory<>("year"));
        durationColumn.setCellValueFactory(new PropertyValueFactory<>("durationMinutes"));

        var noSelection = movieTable.getSelectionModel().selectedItemProperty().isNull();
        deleteButton.disableProperty().bind(noSelection);
        updateButton.disableProperty().bind(noSelection);

        movieTable.setOnKeyPressed(x -> {
            if(x.getCode()== KeyCode.ESCAPE) {
                movieTable.getSelectionModel().clearSelection();
            }
        });

        sortFieldBox.getItems().setAll(MovieSortField.values());
        sortFieldBox.setValue(MovieSortField.ID);
        sortDirectionBox.getItems().setAll(SortDirection.values());
        sortDirectionBox.setValue(SortDirection.ASC);
    }

    public void setService(MovieService service) {
        this.service = service;
        service.addObserver(this);   // de acum tabelul se reincarca la notificarile service-ului
        loadPage();
    }

    /**
     * Called by the service after a movie is added, updated or deleted.
     *
     * @param event - the change
     */
    @Override
    public void update(EntityChangeEvent<Movie> event) {
        loadPage();
        movieTable.refresh();
    }

    @FXML
    private void onSortChanged() {
        if (service == null) return;   // fired while initializing the combo boxes
        pageRequest = new PageRequest(1, PAGE_SIZE);
        loadPage();
    }

    @FXML
    private void onPrevious() {
        pageRequest = pageRequest.prev();
        loadPage();
    }

    @FXML
    private void onNext() {
        pageRequest = pageRequest.next();
        loadPage();
    }

    @FXML
    private void onAdd() {
        openForm(null, "Add movie");
    }

    @FXML
    private void onUpdate() {
        Movie movie = movieTable.getSelectionModel().getSelectedItem();
        openForm(movie,"editmovie");
    }

    @FXML
    private void onDelete() {
        Movie selected = movieTable.getSelectionModel().getSelectedItem();
        if (selected == null)
            return;
        if (!Alerts.confirm(movieTable, "Delete movie",
                "Delete \"" + selected.getTitle() + "\" (id " + selected.getId() + ")?"))
            return;
        try {
            service.deleteMovie(selected.getId());
        } catch (RuntimeException e) {
            Alerts.error(movieTable, "Delete failed", "Error while deleting: " + e.getMessage());
            return;
        }
        Alerts.info(movieTable, "Movie deleted", "\"" + selected.getTitle() + "\" was deleted.");
        // fara loadPage() aici: service-ul notifica fereastra (update)
    }

    private void openForm(Movie movie, String title) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/course/movie-form-view.fxml"));
            Stage dialog = new Stage();
            dialog.setScene(new Scene(loader.load()));
            MovieFormController controller = loader.getController();
            controller.setService(service, movie);
            Stage owner = (Stage) movieTable.getScene().getWindow();
            dialog.initOwner(owner);
            dialog.initModality(Modality.WINDOW_MODAL);
            dialog.getIcons().setAll(owner.getIcons());
            dialog.setTitle(title);
            dialog.setResizable(false);
            dialog.showAndWait();   // fara loadPage() dupa salvare: service-ul notifica fereastra (update)
        } catch (IOException e) {
            Alerts.error(movieTable, "Error", "Cannot open the form: " + e.getMessage());
        }
    }

    private Page<Movie> fetchPage() {
        return service.findOnPage(pageRequest, new Sort<>(sortFieldBox.getValue(), sortDirectionBox.getValue()));
    }

    private void loadPage() {
        try {
            page = fetchPage();
            if (page.number() > page.totalPages()) {   // e.g. the last movie of the last page was deleted
                pageRequest = new PageRequest(page.totalPages(), PAGE_SIZE);
                page = fetchPage();
            }
            movieTable.setItems(FXCollections.observableArrayList(page.items()));
        } catch (RuntimeException e) {
            Alerts.error(movieTable, "Database error", "Error while loading movies: " + e.getMessage());
        }
        pageLabel.setText("Page " + page.number() + "/" + page.totalPages());

        previousButton.setDisable(page.isFirst());
        nextButton.setDisable(page.isLast());
    }
}
