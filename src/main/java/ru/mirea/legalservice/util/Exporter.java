package ru.mirea.legalservice.util;

import ru.mirea.legalservice.model.LegalRequest;

import java.util.List;

/**
 * Контракт выгрузки обращений. Две реализации (Excel и CSV) подставляются
 * в одну и ту же переменную типа Exporter — это и есть полиморфизм.
 */
public interface Exporter {

    void export(List<LegalRequest> requests, String fileName);

    /** Название формата для сообщений пользователю. */
    String getFormatName();

    /** Расширение по умолчанию, если пользователь ввёл имя файла без него. */
    String getExtension();
}
