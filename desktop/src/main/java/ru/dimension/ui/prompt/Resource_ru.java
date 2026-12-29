package ru.dimension.ui.prompt;

import java.util.ListResourceBundle;

public class Resource_ru extends ListResourceBundle {

  private static final Object[][]
      prtText =
      {
          {"pName", "Имя профиля"},
          {"pDesc", "Описание профиля"},
          {"tName", "Имя задания"},
          {"tDesc", "Описание задания"},
          {"cName", "Имя подключения"},
          {"cURL", "URL подключения"},
          {"cUserName", "Имя пользователя"},
          {"cPass", "Пароль"},
          {"cJar", "Путь к jar файлу"},
          {"cDriver", "Драйвер"},
          {"cJmxURL", "JMX host:port или service:jmx url, пусто — локальная JVM"},
          {"cJmxHint", "Пустой URL — мониторинг JVM этого приложения (локальный режим). Учётные данные удалённого подключения передаются без шифрования (без SSL)"},
          {"cOsURL", "host:port для удалённого сбора по SSH, пусто — локальная машина"},
          {"cOsHint", "Пустой URL — сбор CPU, памяти, swap и процессов этой машины. Удалённый сбор по SSH пока не доступен"},
          {"qName", "Имя запроса"},
          {"qDesc", "Описание запроса"},
          {"qSqlText", "Текст SQl"},
          {"mTableName", "Имя таблицы"},
          {"mTableType", "Тип таблицы"},
          {"mTableIndex", "Тип индекса таблицы"},
          {"mTimestamp", "Метка времени таблицы"},
          {"loadMeta", "Загрузка метаданных из базы данных"},
          {"metricName", "Имя метрики"},
          {"metricDef", "По умолчанию"},
          {"xAxis", "Значение по оси X"},
          {"yAxis", "Значение по оси Y"},

          {"btnNew", "Создать"},
          {"btnCopy", "Копировать"},
          {"btnDel", "Удалить"},
          {"btnEdit", "Редактировать"},
          {"btnSave", "Сохранить"},
          {"btnCancel", "Отменить"},

          {"sysErrMsg", "Системная ошибка, смотрите журнал сообщений приложения"},

          {"chartDetailsHint", "Для получения детализации нажмите кнопку Details"},

          {"percentilesTabSettings", "Настройки"},
          {"percentilesTabWindow", "Окно (секунды):"},
          {"percentilesTabNoteNumeric",
               "Перцентили считаются точно (nearest-rank) по сырым значениям колонки внутри каждого "
               + "{0} бакета; пустые бакеты показаны разрывами. "
               + "P50/P90/P95/P99 рисуются только при наличии не менее 2/10/20/100 значений в бакете, "
               + "иначе линия просто повторяет максимум. "
               + "Верх: {1}. Низ: {2}."},
          {"percentilesTabNoteCount",
               "Среднее и перцентили считаются по рейтам за бакет, то есть по числу на {0}, "
               + "в центрированном окне из {1} бакет (≈ {2}), поэтому они стоят под событием и используют ту же единицу, что и главный график. "
               + "Бакеты без строк не рисуются и исключаются из окна. "
               + "Бакет ≈ {3}. Точки, у которых в окне менее {4} бакет, не рисуются. "
               + "P50/P90/P95/P99 рисуются только при наличии не менее 2/10/20/100 {5} в окне, иначе линия просто повторяет максимум."},
          {"percentilesTabNoteCountEmpty",
               "Недостаточно бакет в выбранном диапазоне ({0}) — расширьте период или увеличьте окно."},
          {"percentilesTabP99Hint",
               "P99 требует не менее {0} бакет (≈ {1})"},
          {"percentilesTabMeanWindow", "Mean (окно {0})"},
          {"percentilesTabCountPerBucket", "Count / бакет"},
          {"percentilesTabCountPerBucketClass", "Count / бакет: {0}"},
          {"percentilesTabBottomLabel", "Перцентили"},
          {"percentilesTabBottomRate", "Mean / percentiles (rate{0})"},
          {"percentilesTabBottomRaw", "Mean / percentiles (raw values)"},
          {"percentilesTabNoData", "Нет данных в выбранном диапазоне."},
          {"percentilesTabLoading", "Загрузка, пожалуйста, подождите..."},
          {"percentilesTabUnsupported", "Перцентили поддерживаются только для хранения BerkeleyDB."},
          {"percentilesTabUnsupportedType", "Перцентили недоступны для этого типа колонки."},
          {"percentilesTabLoadFailed", "Невозможно загрузить перцентили. Смотрите журнал."},
          {"percentilesTabUnitSecond", "секунду"},
          {"percentilesTabUnitMinute", "минуту"},
          {"percentilesTabUnitHour", "час", },
          {"percentilesTabUnitDay", "день"},
          {"percentilesTabUnitBucket", "бакет"},

          {"collectStatusSlow", "Источник отвечает медленно, данные приходят примерно раз в {0} с"},
          {"collectStatusStalled", "Нет данных {0} с"},
          {"collectStatusError", "Ошибка сбора данных: {0}"},
          {"collectStatusCountdown", "Обновление через {0} с"},
          {"collectStatusShortOk", "ОК"},
          {"collectStatusShortSlow", "Медленно"},
          {"collectStatusShortStalled", "Нет данных"},
          {"collectStatusShortError", "Ошибка"},
          {"collectStatusTooltipLastPoint", "Последняя точка данных"},
          {"collectStatusTooltipLag", "Текущее отставание"},
          {"collectStatusTooltipTypical", "Типичный интервал обновления"}
      };

  @Override
  protected Object[][] getContents() {
    return prtText;
  }
}
