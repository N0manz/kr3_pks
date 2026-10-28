package ru.mirea.legalservice.fx.controller;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import ru.mirea.legalservice.fx.*;
import ru.mirea.legalservice.model.*;
import java.util.List;

/** Управляет справочником клиентов или юристов. */
public class DirectoryController {
    @FXML private VBox content;
    @FXML private TableView<Person> personTable;
    @FXML private Label stateLabel;
    @FXML private Button editButton;
    @FXML private Button deleteButton;
    private final BackgroundTasks tasks = new BackgroundTasks();
    private boolean lawyerMode;

    public void configure(boolean lawyers) {
        lawyerMode = lawyers;
        Ui.column(personTable, "ФИО", 320, Person::getFullName);
        Ui.column(personTable, "Телефон", 200, Person::getPhone);
        if (lawyers) {
            Ui.column(personTable, "Специализация", 290, person -> ((Lawyer) person).getSpecialization());
            Ui.column(personTable, "Удостоверение", 200, person -> ((Lawyer) person).getLicenseNumber());
        } else {
            Ui.column(personTable, "Email", 290, person -> ((Client) person).getEmail());
            Ui.column(personTable, "Дата регистрации", 200, person -> ((Client) person).getRegisteredAt());
        }
        personTable.setPlaceholder(new Label("Список пуст. Добавьте запись или нажмите «Обновить»."));
        editButton.disableProperty().bind(personTable.getSelectionModel().selectedItemProperty().isNull());
        deleteButton.disableProperty().bind(personTable.getSelectionModel().selectedItemProperty().isNull());
        for (var node : content.getChildren()) node.disableProperty().bind(tasks.busyProperty());
    }

    @FXML
    public void refresh() {
        stateLabel.setText("Загрузка…");
        tasks.<List<? extends Person>>run(() -> lawyerMode ? AppServices.INSTANCE.lawyers.findAll() : AppServices.INSTANCE.clients.findAll(), people -> {
            personTable.setItems(FXCollections.observableArrayList(people));
            personTable.sort();
            stateLabel.setText("Записей: " + people.size());
        }, error -> {
            stateLabel.setText("Данные не обновлены");
            Ui.error(personTable, error);
        });
    }

    @FXML
    private void addPerson() {
        edit(null);
    }

    @FXML
    private void editPerson() {
        Person person = personTable.getSelectionModel().getSelectedItem();
        if (person != null) edit(person);
    }

    private void edit(Person person) {
        String title = lawyerMode ? "Юрист" : "Клиент";
        boolean saved = Ui.<PersonFormController>form(personTable, title, "person-form.fxml",
                controller -> controller.configure(lawyerMode, person));
        if (saved) refresh();
    }

    @FXML
    private void deletePerson() {
        Person person = personTable.getSelectionModel().getSelectedItem();
        if (person == null || !Ui.confirm(personTable, person.getFullName())) return;
        tasks.run(() -> {
            if (lawyerMode) AppServices.INSTANCE.lawyers.delete(person.getId());
            else AppServices.INSTANCE.clients.delete(person.getId());
            return true;
        }, result -> refresh(), error -> Ui.error(personTable, error));
    }
}
