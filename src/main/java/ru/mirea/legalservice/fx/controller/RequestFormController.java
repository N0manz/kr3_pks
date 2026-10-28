package ru.mirea.legalservice.fx.controller;

import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import ru.mirea.legalservice.exception.ValidationException;
import ru.mirea.legalservice.fx.AppServices;
import ru.mirea.legalservice.model.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.Callable;

/** Форма создания обращения и изменения его рабочих сведений. */
public class RequestFormController extends FormController {
    @FXML private ComboBox<Client> clientBox;
    @FXML private ComboBox<ServiceCategory> categoryBox;
    @FXML private ComboBox<Priority> priorityBox;
    @FXML private TextField subjectField;
    @FXML private TextArea descriptionArea;
    @FXML private DatePicker deadlinePicker;
    @FXML private TextField feeField;
    @FXML private Label hintLabel;
    private LegalRequest current;

    public void configure(LegalRequest request, List<Client> clients) {
        current = request;
        clientBox.setItems(FXCollections.observableArrayList(clients));
        categoryBox.getItems().setAll(ServiceCategory.values());
        priorityBox.getItems().setAll(Priority.values());
        priorityBox.setValue(Priority.NORMAL);
        feeField.setText("0.00");
        if (request == null) {
            categoryBox.valueProperty().addListener((value, oldCategory, category) -> {
                if (category != null) deadlinePicker.setValue(LocalDate.now().plusDays(category.getStandardTermDays()));
            });
            if (clients.isEmpty()) hintLabel.setText("Сначала добавьте клиента на вкладке «Клиенты».");
            return;
        }
        for (Client client : clients) {
            if (client.getId() == request.getClientId()) clientBox.setValue(client);
        }
        categoryBox.setValue(request.getCategory());
        priorityBox.setValue(request.getPriority());
        subjectField.setText(request.getSubject());
        descriptionArea.setText(request.getDescription());
        deadlinePicker.setValue(request.getDeadline());
        feeField.setText(request.getFee().toPlainString());
        clientBox.setDisable(true);
        categoryBox.setDisable(true);
        deadlinePicker.setDisable(true);
        feeField.setDisable(true);
        hintLabel.setText("При редактировании изменяются тема, описание и приоритет — по правилам КР №1.");
    }

    @Override
    protected Callable<?> saveAction() {
        String subject = subjectField.getText();
        String description = descriptionArea.getText();
        Priority priority = priorityBox.getValue();
        if (current != null) {
            long id = current.getId();
            return () -> AppServices.INSTANCE.requests.update(id, subject, description, priority);
        }
        Client client = clientBox.getValue();
        if (client == null) throw new ValidationException("Выберите клиента. Если список пуст, сначала создайте клиента.");
        ServiceCategory category = categoryBox.getValue();
        BigDecimal fee;
        try {
            fee = new BigDecimal(feeField.getText().trim().replace(',', '.'));
        } catch (NumberFormatException error) {
            throw new ValidationException("Стоимость: введите число, например 2500.50.");
        }
        LocalDate deadline;
        try {
            deadlinePicker.commitValue();
            deadline = deadlinePicker.getValue();
        } catch (RuntimeException error) {
            throw new ValidationException("Срок исполнения: выберите корректную дату в календаре.");
        }
        long clientId = client.getId();
        return () -> AppServices.INSTANCE.requests.create(clientId, subject, description, category, priority, deadline, fee);
    }
}
