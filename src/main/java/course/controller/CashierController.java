package course.controller;

import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import course.domain.Screening;
import course.service.ScreeningService;
import course.lib.event.EntityChangeEvent;
import course.lib.observer.Observer;

import java.time.format.DateTimeFormatter;

/**
 * A cashier window: sells tickets and shows the free seats.
 * Several cashier windows are open at the same time; all of them observe the same service,
 * so a sale made in one window is seen immediately in all the others.
 * Seminar 12: the sale is asynchronous; the window is not blocked while it runs.
 */
public class CashierController implements Observer<EntityChangeEvent<Screening>> {
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");

    @FXML private TableView<Screening> screeningTable;
    @FXML private TableColumn<Screening, String> movieColumn;
    @FXML private TableColumn<Screening, String> dateColumn;
    @FXML private TableColumn<Screening, String> hallColumn;
    @FXML private TableColumn<Screening, String> priceColumn;
    @FXML private TableColumn<Screening, String> seatsColumn;
    @FXML private Spinner<Integer> ticketsSpinner;
    @FXML private Button sellButton;
    @FXML private Label notificationLabel;

    private ScreeningService service;
    private int pendingSales = 0;   // vanzari pornite din aceasta fereastra si neterminate inca

    @FXML
    private void initialize() {
        // the values are computed from the screening (and its movie), so they are given as lambdas
        movieColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getMovie().getTitle()));
        dateColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getDateTime().format(FORMAT)));
        hallColumn.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getHall()));
        priceColumn.setCellValueFactory(c -> new SimpleStringProperty(String.format("%.2f", c.getValue().getPrice())));
        seatsColumn.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getFreeSeats() + " / " + c.getValue().getCapacity()));

        ticketsSpinner.setValueFactory(new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 10, 1));
        sellButton.disableProperty().bind(screeningTable.getSelectionModel().selectedItemProperty().isNull());
    }

    /**
     * @param service - the service shared by all the cashier windows; this window observes it
     */
    public void setService(ScreeningService service) {
        this.service = service;
        service.addObserver(this);
        loadScreenings();
    }

    /**
     * Called when the window is closed: a closed window must not be notified anymore.
     */
    public void dispose() {
        service.removeObserver(this);
    }

    @FXML
    private void onSell() {
        Screening selected = screeningTable.getSelectionModel().getSelectedItem();
        if (selected == null)
            return;
        saleStarted();
        // TODO(S12) 5: inlocuiti apelul sincron (try/catch de mai jos) cu
        //  service.sellTicketsAsync(selected.getId(), ticketsSpinner.getValue()) - se intoarce imediat,
        //  vanzarea (3 secunde) ruleaza pe un thread al executorului. Cand se termina (thenAccept),
        //  apelati saleFinished(). Callback-ul ruleaza pe un thread din pool, NU pe thread-ul JavaFX
        //  -> folositi Platform.runLater. Nu apelati niciodata get()/join() aici (blocheaza fereastra).
        //  Porniti aplicatia si vindeti: fereastra casei nu se mai blocheaza.
        // TODO(S12) 6: tratati erorile cu exceptionally: saleFinished() si afisati eroarea cu
        //  Alerts.error(screeningTable, "Sale failed", mesaj). ex este o CompletionException,
        //  eroarea reala (ex. "Mai sunt doar 1 locuri libere") este ex.getCause(). Intoarceti null.
        try {
            var future = service.sellTicketsAsync(selected.getId(), ticketsSpinner.getValue());
            future.thenAccept((sc) ->{
                        Platform.runLater(this::saleFinished);
                    })
                    .exceptionally((er) -> {

                        Platform.runLater(()->{
                            Alerts.error(screeningTable, "Sale failed", er.getCause().getMessage());
                            saleFinished();
                        });

                        return null;
                    });
            // no loadScreenings() here: the service notifies all the windows (update)
        } catch (RuntimeException e) {
            Alerts.error(screeningTable, "Sale failed", e.getMessage());
        }
    }

    // casierul poate porni alte vanzari intre timp; ambele metode ruleaza doar pe thread-ul JavaFX
    private void saleStarted() {
        // TODO(S12) 7: a pornit o vanzare noua - numarati-o si afisati pe butonul de vanzare ca sunt
        //  vanzari in curs, ex. "Selling… (2)"
        pendingSales++;
        sellButton.setText(String.format("Selling... (%d)",pendingSales));
    }

    private void saleFinished() {
        // TODO(S12) 8: s-a terminat o vanzare - numarati-o; cand nu mai este nicio vanzare in curs butonul
        //  afiseaza din nou "Sell", altfel "Selling… (n)"
        pendingSales--;
        if(pendingSales == 0) sellButton.setText("Sell");
        else sellButton.setText(String.format("Selling... (%d)",pendingSales));
    }

    /**
     * Called by the service after a sale made in any cashier window.
     *
     * @param event - the screening after the sale
     */
    @Override
    public void update(EntityChangeEvent<Screening> event) {
        // the GUI may be changed only on the JavaFX thread (needed when the sale becomes asynchronous)
        Platform.runLater(() -> {
            loadScreenings();
            if(event.getData().isSoldOut()){
                notificationLabel.setText(String.format("SOLD OUT: %s, %s",
                        event.getData().getMovie().getTitle(),
                        FORMAT.format(event.getData().getDateTime())));
            }
        });
    }

    private void loadScreenings() {
        Screening selected = screeningTable.getSelectionModel().getSelectedItem();
        try {
            screeningTable.setItems(FXCollections.observableList(service.getUpcoming()));
            screeningTable.refresh();   // same ids, new free seats -> force the redraw (as in MovieController)
        } catch (RuntimeException e) {
            Alerts.error(screeningTable, "Database error", "Error while loading screenings: " + e.getMessage());
        }
        if (selected != null)
            screeningTable.getSelectionModel().select(selected);   // equals by id: the same screening stays selected
    }
}
