# КР №1 — консольное приложение «Автосервис»

Java 21, Maven, JDBC, PostgreSQL, Apache POI, CSV.

## Запуск

```powershell
cd C:\java-pks
docker compose up -d

cd autoservice-console
mvn package
java -jar target/autoservice-console.jar
```

База: `jdbc:postgresql://localhost:55433/autoservice`, пользователь `autoservice_app`. Параметры подключения — в `src/main/resources/database.properties`.

## Что реализовано

- слои `ui → service → repository/jdbc → PostgreSQL`;
- `PreparedStatement`, `ResultSet`, try-with-resources;
- клиенты, автомобили, механики, заказ-наряды;
- бизнес-проверки: уникальный номер, один активный заказ на автомобиль, ограничение активных заказов механика, даты и стоимость;
- поиск, фильтрация, сортировка;
- статистика;
- экспорт XLSX (Apache POI) и CSV;
- собственные исключения и понятные сообщения об ошибках.

## Тесты

```powershell
mvn test
```

32 теста: валидатор, сервис заказов, поиск, статистика, CSV- и XLSX-экспорт.
