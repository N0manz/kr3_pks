package ru.mirea.legalservice.fx;

import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.Stage;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import ru.mirea.legalservice.fx.controller.*;
import ru.mirea.legalservice.model.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfSystemProperty(named = "legal.fx.tests", matches = "true")
class FxmlSmokeTest {
    @BeforeAll
    static void startToolkit() throws Exception {
        CountDownLatch ready = new CountDownLatch(1);
        Platform.startup(() -> { Platform.setImplicitExit(false); ready.countDown(); });
        assertTrue(ready.await(15, TimeUnit.SECONDS));
    }

    @AfterAll
    static void stopToolkit() {
        BackgroundTasks.shutdown();
        Platform.exit();
    }

    private <T> T onFx(Callable<T> action) throws Exception {
        FutureTask<T> task = new FutureTask<>(action);
        Platform.runLater(task);
        return task.get(20, TimeUnit.SECONDS);
    }

    @Test
    void loadsMainWindowAndUpdatesFilteredSortedTableFromJdbc() throws Exception {
        Stage stage = onFx(() -> {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/ru/mirea/legalservice/fx/main.fxml"));
            Parent root = loader.load();
            Stage window = new Stage();
            window.setScene(new Scene(root, 1280, 780));
            window.getScene().getStylesheets().add(getClass().getResource("/ru/mirea/legalservice/fx/app.css").toExternalForm());
            window.show();
            return window;
        });
        try {
            long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
            boolean loaded = false;
            while (System.nanoTime() < end) {
                loaded = onFx(() -> !((TableView<?>) stage.getScene().lookup("#requestTable")).getItems().isEmpty());
                if (loaded) break;
                Thread.sleep(50);
            }
            assertTrue(loaded, "Таблица должна загрузить данные PostgreSQL");
            onFx(() -> {
                TableView<?> table = (TableView<?>) stage.getScene().lookup("#requestTable");
                int all = table.getItems().size();
                TextField search = (TextField) stage.getScene().lookup("#searchField");
                search.setText("несуществующее обращение 12345");
                assertTrue(table.getItems().isEmpty());
                search.clear();
                assertEquals(all, table.getItems().size());
                @SuppressWarnings("unchecked") ComboBox<RequestStatus> status = (ComboBox<RequestStatus>) stage.getScene().lookup("#statusFilter");
                status.setValue(RequestStatus.NEW);
                for (Object item : table.getItems()) assertEquals(RequestStatus.NEW, ((LegalRequest) item).getStatus());
                status.setValue(null);
                assertEquals(all, table.getItems().size());
                table.getSelectionModel().selectFirst();
                assertFalse(((TextArea) stage.getScene().lookup("#detailsArea")).getText().isBlank());
                var snapshot = stage.getScene().snapshot(null);
                var image = new java.awt.image.BufferedImage((int) snapshot.getWidth(), (int) snapshot.getHeight(), java.awt.image.BufferedImage.TYPE_INT_ARGB);
                for (int y = 0; y < image.getHeight(); y++) {
                    for (int x = 0; x < image.getWidth(); x++) image.setRGB(x, y, snapshot.getPixelReader().getArgb(x, y));
                }
                javax.imageio.ImageIO.write(image, "png", new java.io.File("target/javafx-main.png"));
                return null;
            });
        } finally {
            onFx(() -> { stage.close(); return null; });
        }
    }

    @Test
    void loadsAndConfiguresAllForms() throws Exception {
        onFx(() -> {
            FXMLLoader request = loader("request-form.fxml");
            request.load();
            request.<RequestFormController>getController().configure(null, List.of());
            FXMLLoader person = loader("person-form.fxml");
            person.load();
            person.<PersonFormController>getController().configure(true, null);
            person.<PersonFormController>getController().configure(false, null);
            FXMLLoader workflow = loader("workflow.fxml");
            workflow.load();
            LegalRequest value = new LegalRequest(1, "Проверка формы", "Описание ситуации", ServiceCategory.CONSULTATION, Priority.NORMAL, null, BigDecimal.ZERO);
            workflow.<WorkflowController>getController().configure(value, List.of(), true);
            workflow.<WorkflowController>getController().configure(value, List.of(), false);
            return null;
        });
    }

    @Test
    void formKeepsInputAfterValidationAndSavesToPostgreSQL() throws Exception {
        List<Client> clients = AppServices.INSTANCE.clients.findAll();
        String subject = "Проверка формы " + java.util.UUID.randomUUID();
        FormSession session = onFx(() -> {
            FXMLLoader loader = loader("request-form.fxml");
            Parent root = loader.load();
            RequestFormController controller = loader.getController();
            controller.configure(null, clients);
            Dialog<ButtonType> dialog = new Dialog<>();
            dialog.getDialogPane().setContent(root);
            dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
            controller.attach(dialog);
            dialog.show();
            TextField topic = (TextField) root.lookup("#subjectField");
            topic.setText(subject);
            Button save = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
            save.fire();
            assertTrue(dialog.isShowing());
            assertFalse(((Label) root.lookup("#errorLabel")).getText().isBlank());
            assertEquals(subject, topic.getText());
            @SuppressWarnings("unchecked") ComboBox<Client> client = (ComboBox<Client>) root.lookup("#clientBox");
            client.setValue(clients.getFirst());
            @SuppressWarnings("unchecked") ComboBox<ServiceCategory> category = (ComboBox<ServiceCategory>) root.lookup("#categoryBox");
            category.setValue(ServiceCategory.CONSULTATION);
            ((TextArea) root.lookup("#descriptionArea")).setText("Описание ситуации для проверки сохранения");
            ((TextField) root.lookup("#feeField")).setText("1250,50");
            save.fire();
            return new FormSession(dialog, controller);
        });
        try {
            long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
            boolean saved = false;
            while (System.nanoTime() < end) {
                saved = onFx(session.controller()::isSaved);
                if (saved) break;
                Thread.sleep(50);
            }
            assertTrue(saved, "Форма должна сохранить обращение");
            assertFalse(onFx(session.dialog()::isShowing));
            boolean found = false;
            for (LegalRequest request : AppServices.INSTANCE.requests.findAll()) {
                if (subject.equals(request.getSubject())) {
                    assertEquals(new BigDecimal("1250.50"), request.getFee());
                    found = true;
                }
            }
            assertTrue(found);
        } finally {
            onFx(() -> { session.dialog().close(); return null; });
            for (LegalRequest request : AppServices.INSTANCE.requests.findAll()) {
                if (subject.equals(request.getSubject())) AppServices.INSTANCE.requests.delete(request.getId());
            }
        }
    }

    private record FormSession(Dialog<ButtonType> dialog, RequestFormController controller) { }

    private FXMLLoader loader(String file) {
        return new FXMLLoader(getClass().getResource("/ru/mirea/legalservice/fx/" + file));
    }
}
