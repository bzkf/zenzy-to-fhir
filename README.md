# zenzy-to-fhir

Map Zenzy `therapie`-table records to FHIR® resources.

## Importing Zenzy .xlsx exports

Besides consuming the Kafka topic, the application can import a folder of Zenzy
.xlsx exports once and exit. It reads the first sheet of every `*.xlsx` file in
the folder, maps each row, and sends the
bundles to the output topic.

| Environment variable          | Default                     | Description                                |
| ----------------------------- | --------------------------- | ------------------------------------------ |
| `XLSX_IMPORT_ENABLED`         | `false`                     | Run the import instead of consuming Kafka. |
| `XLSX_IMPORT_INPUT_DIRECTORY` | `/opt/zenzy-to-fhir/import` | The folder of exports.                     |
| `KAFKA_INPUT_ENABLED`         | `true`                      | Must be `false` while the import runs.     |

The application always exits once the import has ended: with 0 if every file
and row was imported or deliberately skipped, and 1 otherwise. The log names the
file and row of every failure.

The export must have the columns `Datum`, `Zeit`, `Herstellungs-ID`,
`KIS-Patienten-ID`, `Wirkstoff` and `Dosis`. Rows are identified by their
Herstellungs-ID, as Kafka records are: rows without one are skipped.

`lib/src/test/resources/fixtures/zenzy-export-synthetic.xlsx` is a fully
synthetic export in the same format, for tests.

## Snapshot testing

The project makes extensive use of snapshot testing to verify the created FHIR
resources and avoid regressions.
We use <https://github.com/approvals/ApprovalTests.Java> for this.

### Approving changes automatically

Usually, approving a changed snapshots requires manually renaming or moving the
snapshot file from `.received.` to `.approved.`.
If you are facing a lot of changed snapshots and are certain that your changes
are valid, you can automatically approve them:

```sh
APPROVAL_TESTS_USE_REPORTER=AutoApproveReporter ./gradlew test
```

Source: <https://github.com/approvals/ApprovalTests.Java/issues/590>.

You can also run this in a loop to approve indexed snapshots:

```sh
for i in {1..10}; do
    APPROVAL_TESTS_USE_REPORTER=AutoApproveReporter ./gradlew test;
done
```
