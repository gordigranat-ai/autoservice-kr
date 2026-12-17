# КР №2 — JavaFX-клиент «Автосервис»

JavaFX, FXML, CSS, JDBC, PostgreSQL.

## Запуск

Нужен JDK 21 (например, SDK из IntelliJ IDEA). База — PostgreSQL из КР №1 на порту `55433`.

```powershell
cd C:\java-pks
docker compose up -d

cd autoservice-javafx
mvn javafx:run
```

Если IDE не видит JavaFX, выполните:

```powershell
mvn -U dependency:go-offline
mvn -U -DskipTests package
```

и перезагрузите Maven-проект.

## Что реализовано

- FXML-экраны, CSS-оформление, `Stage`/`Scene`/`Node`;
- `ObservableList → FilteredList → SortedList → TableView`;
- `ViewLoader` и controller factory;
- прямое JDBC-подключение через `AppContext`;
- карточки заказ-нарядов, справочники клиентов/автомобилей/механиков;
- поиск, фильтры, сортировка;
- 8 статистических карточек и 2 диаграммы;
- экспорт CSV.

## Тесты

```powershell
mvn test
```

29 тестов.
