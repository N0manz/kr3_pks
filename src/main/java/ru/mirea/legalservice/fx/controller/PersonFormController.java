package ru.mirea.legalservice.fx.controller;

import javafx.fxml.FXML;
import javafx.scene.control.*;
import ru.mirea.legalservice.fx.AppServices;
import ru.mirea.legalservice.model.*;
import java.util.concurrent.Callable;

/** Форма клиента или юриста с общей контактной информацией. */
public class PersonFormController extends FormController {
    @FXML private TextField nameField;
    @FXML private TextField phoneField;
    @FXML private TextField extraField;
    @FXML private Label extraLabel;
    @FXML private Label categoryLabel;
    @FXML private ComboBox<ServiceCategory> categoryBox;
    private boolean lawyerMode;
    private Person current;

    public void configure(boolean lawyer, Person person) {
        lawyerMode = lawyer;
        current = person;
        extraLabel.setText(lawyer ? "Удостоверение *" : "Email *");
        categoryBox.getItems().setAll(ServiceCategory.values());
        categoryBox.setVisible(lawyer);
        categoryBox.setManaged(lawyer);
        categoryLabel.setVisible(lawyer);
        categoryLabel.setManaged(lawyer);
        if (person == null) return;
        nameField.setText(person.getFullName());
        phoneField.setText(person.getPhone());
        if (person instanceof Client client) extraField.setText(client.getEmail());
        if (person instanceof Lawyer value) {
            extraField.setText(value.getLicenseNumber());
            categoryBox.setValue(value.getSpecialization());
        }
    }

    @Override
    protected Callable<?> saveAction() {
        String name = nameField.getText();
        String phone = phoneField.getText();
        String extra = extraField.getText();
        ServiceCategory category = categoryBox.getValue();
        if (lawyerMode) {
            if (current == null) return () -> AppServices.INSTANCE.lawyers.create(name, phone, category, extra);
            long id = current.getId();
            return () -> AppServices.INSTANCE.lawyers.update(id, name, phone, category, extra);
        }
        if (current == null) return () -> AppServices.INSTANCE.clients.create(name, phone, extra);
        long id = current.getId();
        return () -> AppServices.INSTANCE.clients.update(id, name, phone, extra);
    }
}
