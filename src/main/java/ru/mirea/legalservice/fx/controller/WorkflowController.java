package ru.mirea.legalservice.fx.controller;

import javafx.fxml.FXML;
import javafx.scene.control.*;
import ru.mirea.legalservice.exception.ValidationException;
import ru.mirea.legalservice.fx.AppServices;
import ru.mirea.legalservice.model.*;
import java.util.List;
import java.util.concurrent.Callable;

/** Назначает профильного юриста или выполняет переход статуса. */
public class WorkflowController extends FormController {
    @FXML private Label hintLabel;
    @FXML private Label lawyerLabel;
    @FXML private ComboBox<Lawyer> lawyerBox;
    @FXML private Label statusLabel;
    @FXML private ComboBox<RequestStatus> statusBox;
    @FXML private Label resolutionLabel;
    @FXML private TextArea resolutionArea;
    private long requestId;
    private boolean assignment;

    public void configure(LegalRequest request, List<Lawyer> lawyers, boolean assign) {
        requestId = request.getId();
        assignment = assign;
        hintLabel.setText(request.getSubject() + "\nТекущий статус: " + request.getStatus());
        show(lawyerLabel, assign);
        show(lawyerBox, assign);
        show(statusLabel, !assign);
        show(statusBox, !assign);
        show(resolutionLabel, false);
        show(resolutionArea, false);
        if (assign) {
            for (Lawyer lawyer : lawyers) {
                if (lawyer.getSpecialization() == request.getCategory()) lawyerBox.getItems().add(lawyer);
            }
            if (lawyerBox.getItems().isEmpty()) hintLabel.setText(hintLabel.getText() + "\nДобавьте юриста нужной специализации на вкладке «Юристы».");
        } else {
            for (RequestStatus status : RequestStatus.values()) {
                if (status != RequestStatus.ASSIGNED && request.getStatus().canTransitionTo(status)) {
                    statusBox.getItems().add(status);
                }
            }
            statusBox.valueProperty().addListener((value, oldStatus, status) -> {
                show(resolutionLabel, status == RequestStatus.CLOSED);
                show(resolutionArea, status == RequestStatus.CLOSED);
            });
        }
    }

    private void show(javafx.scene.Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }

    @Override
    protected Callable<?> saveAction() {
        if (assignment) {
            Lawyer lawyer = lawyerBox.getValue();
            if (lawyer == null) throw new ValidationException("Выберите юриста нужной специализации.");
            long lawyerId = lawyer.getId();
            return () -> AppServices.INSTANCE.requests.assignLawyer(requestId, lawyerId);
        }
        RequestStatus status = statusBox.getValue();
        if (status == null) throw new ValidationException("Выберите новый статус.");
        String resolution = resolutionArea.getText();
        if (status == RequestStatus.CLOSED) return () -> AppServices.INSTANCE.requests.close(requestId, resolution);
        return () -> AppServices.INSTANCE.requests.changeStatus(requestId, status);
    }
}
