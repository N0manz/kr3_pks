package ru.mirea.legalservice.fx.controller;

import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.event.ActionEvent;
import ru.mirea.legalservice.fx.BackgroundTasks;
import ru.mirea.legalservice.fx.Ui;
import java.util.concurrent.Callable;

/** Сохраняет форму в фоне и оставляет введённые значения при ошибке. */
public abstract class FormController {
    @FXML protected Label errorLabel;
    private final BackgroundTasks tasks = new BackgroundTasks();
    private boolean saved;

    protected abstract Callable<?> saveAction();

    public void attach(Dialog<ButtonType> dialog) {
        Button save = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
        save.setText("Сохранить");
        ((Button) dialog.getDialogPane().lookupButton(ButtonType.CANCEL)).setText("Отмена");
        dialog.getDialogPane().disableProperty().bind(tasks.busyProperty());
        dialog.setOnCloseRequest(event -> {
            if (tasks.busyProperty().get()) event.consume();
        });
        save.addEventFilter(ActionEvent.ACTION, event -> {
            event.consume();
            try {
                Callable<?> action = saveAction();
                errorLabel.setText("Сохранение…");
                tasks.run(action, result -> {
                    saved = true;
                    dialog.setResult(ButtonType.OK);
                    dialog.close();
                }, error -> errorLabel.setText(Ui.message(error)));
            } catch (RuntimeException error) {
                errorLabel.setText(Ui.message(error));
            }
        });
    }

    public boolean isSaved() {
        return saved;
    }
}
