package ru.mirea.legalservice.fx.controller;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import ru.mirea.legalservice.fx.*;
import java.util.Map;

/** Показывает общую статистику по данным PostgreSQL. */
public class StatisticsController {
    @FXML private VBox content;
    @FXML private TableView<Map.Entry<String, String>> statisticsTable;
    @FXML private Label stateLabel;
    private final BackgroundTasks tasks = new BackgroundTasks();

    @FXML
    private void initialize() {
        Ui.column(statisticsTable, "Показатель", 620, Map.Entry::getKey);
        Ui.column(statisticsTable, "Значение", 350, Map.Entry::getValue);
        statisticsTable.setPlaceholder(new Label("Нажмите «Обновить статистику»."));
        for (var node : content.getChildren()) node.disableProperty().bind(tasks.busyProperty());
    }

    @FXML
    public void refresh() {
        stateLabel.setText("Расчёт по всем обращениям…");
        tasks.run(() -> AppServices.INSTANCE.statistics.collect(), statistics -> {
            statisticsTable.setItems(FXCollections.observableArrayList(statistics.entrySet()));
            stateLabel.setText("Статистика по всей базе; фильтры вкладки обращений не применяются.");
        }, error -> {
            stateLabel.setText("Статистика не обновлена");
            Ui.error(statisticsTable, error);
        });
    }
}
