package ru.mirea.legalservice.fx;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.stage.Window;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.mirea.legalservice.exception.AppException;
import ru.mirea.legalservice.fx.controller.FormController;
import java.io.IOException;
import java.sql.SQLException;
import java.util.function.Consumer;
import java.util.function.Function;

/** Общие таблицы, диалоги и понятные сообщения об ошибках. */
public final class Ui {
    private static final Logger LOG = LoggerFactory.getLogger(Ui.class);
    private Ui() { }

    public static <T, V> void column(TableView<T> table, String title, double width, Function<T, V> value) {
        TableColumn<T, V> column = new TableColumn<>(title);
        column.setPrefWidth(width);
        column.setCellValueFactory(cell -> new ReadOnlyObjectWrapper<>(value.apply(cell.getValue())));
        table.getColumns().add(column);
    }

    public static Window owner(Node node) {
        return node.getScene().getWindow();
    }

    public static boolean confirm(Node node, String text) {
        return confirm(node, "Удалить выбранную запись?", text);
    }

    public static boolean confirm(Node node, String title, String text) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, text, ButtonType.YES, ButtonType.NO);
        alert.initOwner(owner(node));
        alert.setTitle("Подтверждение");
        alert.setHeaderText(title);
        return alert.showAndWait().orElse(ButtonType.NO) == ButtonType.YES;
    }

    public static void error(Node node, Throwable error) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message(error), ButtonType.OK);
        alert.initOwner(owner(node));
        alert.setTitle("Не удалось выполнить действие");
        alert.setHeaderText("Проверьте данные и повторите попытку");
        alert.showAndWait();
    }

    public static String message(Throwable error) {
        LOG.error("Ошибка операции", error);
        Throwable cause = error;
        while (cause != null) {
            if (cause instanceof SQLException sql) {
                String state = sql.getSQLState();
                if ("23505".equals(state)) return "Такой email или номер удостоверения уже существует.";
                if ("23503".equals(state)) return "Запись связана с другими данными. Обновите список и проверьте обращения.";
                if ("23514".equals(state) || "22001".equals(state) || "22003".equals(state)) {
                    return "Значения нарушают ограничения базы данных. Проверьте длину полей, даты и стоимость.";
                }
                return "Нет доступа к данным. Проверьте PostgreSQL, схему КР №1 и параметры db.properties, затем нажмите «Обновить».";
            }
            cause = cause.getCause();
        }
        if (error instanceof AppException) return error.getMessage();
        return "Не удалось выполнить операцию. Повторите попытку; подробности записаны в журнал.";
    }

    public static <T extends FormController> boolean form(Node owner, String title, String file, Consumer<T> setup) {
        try {
            FXMLLoader loader = new FXMLLoader(Ui.class.getResource("/ru/mirea/legalservice/fx/" + file));
            Dialog<ButtonType> dialog = new Dialog<>();
            dialog.initOwner(owner(owner));
            dialog.setTitle(title);
            dialog.getDialogPane().setContent(loader.load());
            dialog.getDialogPane().getStylesheets().add(Ui.class.getResource("/ru/mirea/legalservice/fx/app.css").toExternalForm());
            dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
            dialog.setResizable(true);
            T controller = loader.getController();
            setup.accept(controller);
            controller.attach(dialog);
            dialog.showAndWait();
            return controller.isSaved();
        } catch (IOException | RuntimeException error) {
            error(owner, error);
            return false;
        }
    }
}
