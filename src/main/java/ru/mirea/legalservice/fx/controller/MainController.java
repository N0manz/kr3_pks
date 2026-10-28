package ru.mirea.legalservice.fx.controller;

import javafx.application.Platform;
import javafx.collections.*;
import javafx.collections.transformation.*;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import ru.mirea.legalservice.fx.*;
import ru.mirea.legalservice.model.*;
import ru.mirea.legalservice.service.RequestFilter;
import ru.mirea.legalservice.util.*;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Управляет таблицей обращений, поиском, формами и экспортом. */
public class MainController {
    @FXML private TabPane tabs;
    @FXML private VBox requestContent;
    @FXML private TableView<LegalRequest> requestTable;
    @FXML private TextField searchField;
    @FXML private ComboBox<RequestStatus> statusFilter;
    @FXML private ComboBox<ServiceCategory> categoryFilter;
    @FXML private CheckBox overdueFilter;
    @FXML private TextArea detailsArea;
    @FXML private Label countLabel;
    @FXML private Label stateLabel;
    @FXML private Button editButton;
    @FXML private Button deleteButton;
    @FXML private Button assignButton;
    @FXML private Button statusButton;
    @FXML private DirectoryController clientsViewController;
    @FXML private DirectoryController lawyersViewController;
    @FXML private StatisticsController statisticsViewController;
    private final ObservableList<LegalRequest> requests = FXCollections.observableArrayList();
    private final FilteredList<LegalRequest> filtered = new FilteredList<>(requests);
    private final SortedList<LegalRequest> sorted = new SortedList<>(filtered);
    private final BackgroundTasks tasks = new BackgroundTasks();
    private List<Client> clients = List.of();
    private List<Lawyer> lawyers = List.of();

    @FXML
    private void initialize() {
        Ui.column(requestTable, "Тема", 270, LegalRequest::getSubject);
        Ui.column(requestTable, "Клиент", 210, LegalRequest::getClientName);
        Ui.column(requestTable, "Юрист", 210, LegalRequest::getLawyerName);
        Ui.column(requestTable, "Вид услуги", 190, LegalRequest::getCategory);
        Ui.column(requestTable, "Статус", 155, LegalRequest::getStatus);
        Ui.column(requestTable, "Приоритет", 100, LegalRequest::getPriority);
        Ui.column(requestTable, "Зарегистрировано", 135, LegalRequest::getCreatedAt);
        Ui.column(requestTable, "Срок", 115, LegalRequest::getDeadline);
        Ui.column(requestTable, "Стоимость, руб.", 140, LegalRequest::getFee);
        sorted.comparatorProperty().bind(requestTable.comparatorProperty());
        requestTable.setItems(sorted);
        requestTable.setPlaceholder(new Label("Нет обращений. Измените фильтры или добавьте запись."));
        for (var node : requestContent.getChildren()) node.disableProperty().bind(tasks.busyProperty());
        statusFilter.getItems().add(null);
        statusFilter.getItems().addAll(RequestStatus.values());
        categoryFilter.getItems().add(null);
        categoryFilter.getItems().addAll(ServiceCategory.values());
        searchField.textProperty().addListener((value, oldText, text) -> applyFilters());
        statusFilter.valueProperty().addListener((value, oldStatus, status) -> applyFilters());
        categoryFilter.valueProperty().addListener((value, oldCategory, category) -> applyFilters());
        overdueFilter.selectedProperty().addListener((value, oldFlag, flag) -> applyFilters());
        sorted.addListener((ListChangeListener<LegalRequest>) change -> updateCount());
        requestTable.getSelectionModel().selectedItemProperty().addListener((value, oldRequest, request) -> showDetails(request));
        requestTable.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2 && !editButton.isDisabled()) editRequest();
        });
        clientsViewController.configure(false);
        lawyersViewController.configure(true);
        tabs.getSelectionModel().selectedIndexProperty().addListener((value, oldIndex, index) -> {
            switch (index.intValue()) {
                case 0 -> refresh();
                case 1 -> clientsViewController.refresh();
                case 2 -> lawyersViewController.refresh();
                case 3 -> statisticsViewController.refresh();
                default -> { }
            }
        });
        showDetails(null);
        Platform.runLater(this::refresh);
    }

    @FXML
    private void refresh() {
        LegalRequest selected = requestTable.getSelectionModel().getSelectedItem();
        long selectedId = selected == null ? -1 : selected.getId();
        stateLabel.setText("Загрузка из PostgreSQL…");
        tasks.run(() -> new Snapshot(AppServices.INSTANCE.requests.findAll(),
                AppServices.INSTANCE.clients.findAll(), AppServices.INSTANCE.lawyers.findAll()), data -> {
            clients = data.clients();
            lawyers = data.lawyers();
            requests.setAll(data.requests());
            applyFilters();
            requestTable.getSelectionModel().clearSelection();
            for (LegalRequest request : sorted) {
                if (request.getId() == selectedId) requestTable.getSelectionModel().select(request);
            }
            showDetails(requestTable.getSelectionModel().getSelectedItem());
            stateLabel.setText("Данные обновлены");
        }, error -> {
            stateLabel.setText("Данные не обновлены. Проверьте соединение и нажмите «Обновить».");
            Ui.error(requestTable, error);
        });
    }

    private void applyFilters() {
        RequestFilter filter = new RequestFilter(searchField.getText(), statusFilter.getValue(),
                categoryFilter.getValue(), overdueFilter.isSelected());
        filtered.setPredicate(filter::matches);
        updateCount();
    }

    private void updateCount() {
        countLabel.setText("Показано: " + sorted.size() + " из " + requests.size());
    }

    @FXML
    private void resetFilters() {
        searchField.clear();
        statusFilter.setValue(null);
        categoryFilter.setValue(null);
        overdueFilter.setSelected(false);
    }

    @FXML
    private void addRequest() {
        boolean saved = Ui.<RequestFormController>form(requestTable, "Новое обращение", "request-form.fxml",
                controller -> controller.configure(null, clients));
        if (saved) refresh();
    }

    @FXML
    private void editRequest() {
        LegalRequest request = requestTable.getSelectionModel().getSelectedItem();
        if (request == null) return;
        boolean saved = Ui.<RequestFormController>form(requestTable, "Изменение обращения", "request-form.fxml",
                controller -> controller.configure(request, clients));
        if (saved) refresh();
    }

    @FXML
    private void deleteRequest() {
        LegalRequest request = requestTable.getSelectionModel().getSelectedItem();
        if (request == null || !Ui.confirm(requestTable, request.getSubject())) return;
        tasks.run(() -> {
            AppServices.INSTANCE.requests.delete(request.getId());
            return true;
        }, result -> refresh(), error -> Ui.error(requestTable, error));
    }

    @FXML
    private void assignLawyer() {
        workflow(true);
    }

    @FXML
    private void changeStatus() {
        workflow(false);
    }

    private void workflow(boolean assignment) {
        LegalRequest request = requestTable.getSelectionModel().getSelectedItem();
        if (request == null) return;
        String title = assignment ? "Назначение юриста" : "Изменение статуса";
        boolean saved = Ui.<WorkflowController>form(requestTable, title, "workflow.fxml",
                controller -> controller.configure(request, lawyers, assignment));
        if (saved) refresh();
    }

    private void showDetails(LegalRequest request) {
        boolean absent = request == null;
        editButton.setDisable(absent || request.getStatus().isFinal());
        deleteButton.setDisable(absent || request.getStatus() != RequestStatus.NEW);
        assignButton.setDisable(absent || (request.getStatus() != RequestStatus.NEW && request.getStatus() != RequestStatus.ASSIGNED));
        statusButton.setDisable(absent || request.getStatus().isFinal());
        if (absent) {
            detailsArea.setText("Выберите обращение для просмотра описания, результата и контактов участников.");
            return;
        }
        StringBuilder text = new StringBuilder("Обращение №" + request.getId() + " — " + request.getSubject());
        text.append("\nОписание: ").append(request.getDescription());
        text.append("\nКлиент: ").append(request.getClientName());
        for (Client client : clients) {
            if (client.getId() == request.getClientId()) text.append(" | ").append(client.getPhone()).append(" | ").append(client.getEmail());
        }
        text.append("\nЮрист: ").append(request.getLawyerName() == null ? "не назначен" : request.getLawyerName());
        for (Lawyer lawyer : lawyers) {
            if (Long.valueOf(lawyer.getId()).equals(request.getLawyerId())) text.append(" | ").append(lawyer.getPhone()).append(" | ").append(lawyer.getSpecialization());
        }
        text.append("\nСтатус: ").append(request.getStatus());
        if (request.isOverdue()) text.append(" | Срок исполнения истёк");
        if (request.getResolution() != null) text.append("\nРезультат: ").append(request.getResolution());
        if (request.getClosedAt() != null) text.append("\nДата закрытия: ").append(request.getClosedAt());
        detailsArea.setText(text.toString());
    }

    @FXML
    private void exportData() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Экспорт показанных обращений");
        FileChooser.ExtensionFilter csv = new FileChooser.ExtensionFilter("CSV (*.csv)", "*.csv");
        FileChooser.ExtensionFilter excel = new FileChooser.ExtensionFilter("Excel (*.xlsx)", "*.xlsx");
        chooser.getExtensionFilters().addAll(csv, excel);
        chooser.setInitialFileName("обращения.csv");
        File file = chooser.showSaveDialog(Ui.owner(requestTable));
        if (file == null) return;
        Exporter exporter = chooser.getSelectedExtensionFilter() == excel ? new ExcelExporter() : new CsvExporter();
        String destination = file.getAbsolutePath();
        if (!destination.toLowerCase(java.util.Locale.ROOT).endsWith(exporter.getExtension())) {
            destination += exporter.getExtension();
            if (java.nio.file.Files.exists(java.nio.file.Path.of(destination))
                    && !Ui.confirm(requestTable, "Заменить существующий файл?", destination)) return;
        }
        String path = destination;
        List<LegalRequest> snapshot = new ArrayList<>(requestTable.getItems());
        stateLabel.setText("Экспорт…");
        tasks.run(() -> {
            exporter.export(snapshot, path);
            return snapshot.size();
        }, count -> stateLabel.setText("Экспортировано обращений: " + count + ". Файл: " + path), error -> {
            stateLabel.setText("Экспорт не выполнен");
            Ui.error(requestTable, error);
        });
    }

    private record Snapshot(List<LegalRequest> requests, List<Client> clients, List<Lawyer> lawyers) { }
}
