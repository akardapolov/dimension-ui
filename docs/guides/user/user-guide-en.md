# Dimension UI

## Contents

- [Program description](#program-description)
    - [General information](#general-information)
    - [Application Areas](#application-areas)
    - [Minimum technical requirements](#minimum-technical-requirements)
    - [Getting started with the project](#getting-started-with-the-project)
        - [Building the Project](#building-the-project)
        - [Installation and configuration](#installation-and-configuration)
- [Configuration management](#configuration-management)
- [Data collection](#data-collection)
- [Data storage](#data-storage)
- [Templates for data collection](#templates-for-data-collection)
- [Data visualization](#data-visualization)
- [Data analysis](#data-analysis)
- [Reporting system](#reporting-system)
- [Specialised Ad-hoc data queries](#specialised-ad-hoc-data-queries)
- [Algorithm](#algorithm)
- [Application areas](#application-areas)
- [Screencast](#screencast)
- [Support](#support)

## Program Description
**Dimension UI** is a desktop application designed to collect, store, visualize and analyze time series data.

### General Information

Key Features of **Dimension UI**:
- **Real-time data collection and analysis**: Data is collected in real time, enabling users to monitor metrics online, analyze responses to various types of impacts, review historical data, and perform comparative analysis with other indicators.
- **Flexible and rapid configuration of data collection profiles**: This feature is particularly useful when speed is critical, allowing users to quickly gather specialized statistical data for a more detailed evaluation of system or component characteristics.
- **Local storage in the specialized **Dimension DB** database** (project repositories on [**GitFlic**](https://gitflic.ru/project/akardapolov/dimension-db) and [**GitHub**](https://github.com/akardapolov/dimension-db))—a block-columnar database with built-in data compression and deduplication.
- **Advanced time-series data mining capabilities** using [Matrix Profile](https://www.cs.ucr.edu/~eamonn/MatrixProfile.html) and ARIMA.
- **Time-series data visualization** from external databases via JDBC with automatic SQL query generation for data sources (No-code mode).
- **Dashboard system** for displaying metrics from multiple sources in a single interface. Quick access to metrics simplifies user workflows when reviewing large volumes of analytical data.
- **Built-in reporting system** for generating PDF reports based on collected data for further analysis.

[Return to Contents](#Contents)

### Application Areas
1. Monitoring information systems, hardware and software systems, and databases in real time;
2. Evaluation of hardware and software systems during load and stress testing, preparation of reports based on testing results;
3. Monitoring the parameters of the Internet of Things (IoT) devices;
4. Solving the problems of complex monitoring of information security of systems with access to data sources via the JDBC and HTTP API (Prometheus, JSON);
5. Using the application for training in courses related to data processing and analysis, which require quick setup of data collection from test systems, visualization with the ability to perform advanced data analysis to demonstrate certain concepts, for example, for training system administrators, database administrators, developers and analysts;
6. Diagnostics of problems in the operation of complex systems providing APIs for access to monitoring data via JDBC and HTTP (Prometheus, JSON). For example, for detailed diagnostics of the operation of systems and their components in a heterogeneous environment, Java microservices working with a database;
7. Visualization and multidimensional analysis of collected time series data in a local database in real time, historically, and predictive analytics for various types of applications via JDBC and HTTP (Prometheus, JSON);
8. Visualization and multidimensional analysis of time series data for tables and views in external Postgres, Oracle, Microsoft SQL Server, ClickHouse databases via JDBC protocol without writing SQL (No-code mode);

[Return to Contents](#Contents)

## Minimum technical requirements
**Dimension DB** is compatible with Java 25+ and comes with a small set of dependencies.

### Hardware requirements

Table 1. Hardware requirements

| Parameter        | Description                                                                                                                        |
|:-----------------|:-----------------------------------------------------------------------------------------------------------------------------------|
| CPU and RAM      | Processor with a frequency of at least 500 MHz and a memory capacity of at least 250 MB, depending on the volume of processed data |
| CPU architecture | Intel 64-bit (x86_64), AMD 64-bit (x86_64), Arm 64-bit (aarch64)                                                                   |
| Disk             | Disk size depending on the volume of processed data                                                                                |

### Software requirements

Table 2. Software requirements

| Software     | Requirements             |
|:-------------|:-------------------------|
| Java         | Java version 25+         |
| Maven        | Not lower than version 3 |
| Git          | Latest current version   |
| Dimension-DB | Latest current version   |
| Dimension-DI | Latest current version   |

### Operating system requirements

Table 3. Operating system requirements

| Software         | Requirements          |
|:-----------------|:----------------------|
| Operating system | Windows, Linux, MacOS |

[Return to Contents](#contents)

### Getting started with the project

## Building the Project

To compile the application into an executable jar file, do the following:

1. Install JDK version 25 or higher, Maven and Git on your local computer:
    ```shell
    java -version  
    mvn -version
    git --version 
    ``` 
2. The `Dimension-UI` application depends on `Dimension-DI`, `Dimension-DB` and `Dimension-TT`, which must be installed first. Their versions must match the project revision (`${revision}`), otherwise the build will fail:

> **Important:** the project revision value (`${revision}`) is defined in the root `pom.xml` in the `<revision>` property. Use exactly this value in the `-Drevision=...` parameter when building dependent modules and the application itself. The version values in the examples below are for illustration only and may differ from the current revision in `pom.xml`.

    ```shell
    git clone <Dimension-DI URL>
    cd dimension-di
    mvn clean install -Drevision=<revision from the root pom.xml>
    ```
    ```shell
    git clone <Dimension-DB URL>
    cd dimension-db
    mvn clean install -Drevision=<revision from the root pom.xml>
    ```
    ```shell
    git clone <Dimension-TT URL>
    cd dimension-tt
    mvn clean install -Drevision=<revision from the root pom.xml>
    ```

> **Note:** The clone URLs are available on the project pages. Open the project page and copy the repository URL from the "Code" / "Clone" section.

3. Download the source codes of the application to your local computer using Git:

    ```shell
    git clone <Dimension-UI URL>
    cd dimension-ui
    ```

4. Compile and install modules for project using Maven:
    ```shell
    mvn clean compile
    mvn clean install -U
   ```

5. Execute the Maven command to build an executable jar file with tests running:
    ```shell
     mvn clean package
    ```

6. To build with an explicit version (override `${revision}` for this build). Take the revision value from the `<revision>` property in the root `pom.xml`:
    ```shell
    mvn clean install -Drevision=<revision from the root pom.xml>
    ```

The executable jar file with launch scripts for Windows/Linux will be in the `dimension-ui-<VERSION>.zip` archive at the relative path desktop/target

[Return to Contents](#contents)

## Installation and configuration

- Windows Platform, run.bat
    ```shell
    SET JAVA_HOME=C:\PROGRAM FILES\JAVA\jdk-25  
    SET JAVA_EXE="%JAVA_HOME%\bin\java.exe"
    chcp 65001
  
    %JAVA_EXE% -Xmx1024m -DtestMode=false -Dfile.encoding=UTF8 -jar desktop-1.0-SNAPSHOT-jar-with-dependencies.jar
    ```
- Linux platform, run.sh
  ```shell
    #!/bin/bash
  
    export JAVA_HOME=/usr/lib/jvm/java-25-openjdk-amd64
    export JAVA_EXE=$JAVA_HOME/bin/java
    export LANG=en_US.UTF-8

    $JAVA_EXE -Xmx1024m -DtestMode=false -Dfile.encoding=UTF8 -jar desktop-1.0-SNAPSHOT-jar-with-dependencies.jar
  ```

To start working with the application you need to run the executable file **run.bat/run.sh**

[Return to Contents](#contents)

## Configuration management

The configuration of **Dimension UI** application consists of several main entities including **Profile**, **Task**, **Connection** and **Request**.

In the **Configuration** dialog the top of the window has two tabs: **Model** — the configuration of the models (profiles, tasks, connections and queries) described in this section, and **UI** — the application interface settings. Next to the tabs is the **View the hierarchy** checkbox and the **Ping All** (F5) button, which rechecks the connection to all data sources.

- A **Profile** is a repository of information about a particular profile, including its name, a brief description and list of tasks to be performed when you start this profile.

![Profile](media/config/profile.png)

- **Task**, in turn, is an entity that contains a list of queries that must be executed within this task. Each task also contains the name of the request, a brief description, the connection and the frequency of queries to the remote system.

![Task](media/config/task.png)

- **Connection** is an entity that contains all the necessary information about the details of the connection to a data source. Four connection types are supported: **JDBC**, **HTTP** (Prometheus), **JMX** and **OS**. Connection attributes: name, URL, username, password, and (for JDBC) the jar file location and the JDBC Driver class name.
  The connections table additionally shows a **Status** column with a status icon: a green check — the connection is established, a red cross — the connection is not established, an orange clock — the connection is in progress. For an unestablished connection you can click the **Status** icon to retry the connection.

![Connection](media/config/connection.png)

  The **JDBC** tab contains the fields: Name, URL, User name, Password, Jar (jar file path) and Driver (driver class).
  The **HTTP** tab contains the fields: Name, URL, Method (GET) and Parse type (Prometheus or Json), as well as the **Load** button to load metadata from the source.
  The **JMX** tab contains the fields: Name, URL, User name and Password. An empty URL monitors this application JVM (local mode); remote credentials are sent unencrypted (no SSL).
  The **OS** tab contains the fields: Name, URL, User name and Password. An empty URL collects CPU, memory, swap and processes of this machine; remote collection over SSH is not available yet.

![Connection JMX](media/config/connection-jmx.png)

![Connection OS](media/config/connection-os.png)

![Connection HTTP](media/config/connection-http.png)

  At the bottom of the connection panel there is the **List of templates** with the **Copy from template** button, which copies the connection parameters from a pre-created template.

- **Queries** are textual descriptions of SQL queries that are sent to the server to retrieve data. Each query also contains information about the name of the query, a short description, the way of filling the data (locally or on the server)  and data loading mode (direct, JDBC in real time, batch data loading from JDBC source).

![Query main](media/config/query-main.png)

Methods of filling data (set in the **Gather data SQL** element):

- **BY_CLIENT_JDBC** — data are collected on the client from a JDBC source and stored locally; the timestamps are tracked by the application;
- **BY_SERVER_JDBC** — data are filled on the server by a separate process, and we only load them locally; the application tracks the timestamp of the last loaded record;
- **BY_CLIENT_HTTP** — data are collected on the client from an HTTP source (Prometheus);
- **BY_CLIENT_JMX** — data are collected on the client from a JMX source (JVM monitoring);
- **BY_CLIENT_OS** — data are collected on the client from an OS source (CPU, memory, swap and processes of this machine).

Inside the query interface there are also metadata entities for the local database table and metrics.

- **Metadata** contains information about the table configuration in the local DBase engine data repository according to the query data. Table metadata: name, storage type (regular table or table for storing time series data), indexing type (local or global), data compression, table column for time tracking, metadata of table columns.  The interface also displays the connection to the job data source in which the query is executed. This is needed in order to load metadata on the query into the local storage.

![Query metadata](media/config/query-metadata.png)

- **Metrics** is an entity for displaying specially prepared statistics.
  Attributes of metrics: name, X axis (column name), Y axis (column name), grouping of data (by column), function (way of processing of displayed data), way of graphical data displaying (linear, stacked graphs), default value (when displaying detail data for stacked plots). At the bottom there is a list of all the metrics for the given query are displayed at the bottom.

![Query metrics](media/config/query-metrics.png)

- **UI tab** — application interface settings. On the left there is an area list: **Chart** (charts) and **Model navigation** (navigation by the model).

  In the **Chart** area you can configure how charts are displayed. The **Hide / Show Zones** section provides the checkboxes: **Built-in legend**, **Y-axis** with the nested options **Label** and **Values**, **X-axis** with the nested options **Label** and **Values**, **Plot insets** and **Chart padding**. The **Legend** section lets you enable **Fixed legend size** and choose the width — **100 px**, **150 px** or **200 px**. The **Value** section provides **Abbreviate values** and **Fixed value axis size** with the width choice — **40 px**, **50 px** or **60 px**. The **Size** section sets the **Chart area** height in pixels for single-chart cards (Dashboard, Preview and Breakdown), and the **Chart / detail split** in percent for cards with a detail panel (Workspace, Details, Report and Ad-hoc). The split defines the chart share of the card height, while the remaining height is used by the detail area; cards with a detail panel still fill the visible area automatically. On the right a live chart preview is shown and it updates as you change the settings.

  ![Chart settings](media/config/ui-chart.png)

  In the **Model navigation** area you configure how the model is navigated for each tab: **WORKSPACE**, **DASHBOARD** and **PLAYGROUND**. For each tab two modes are available: **Tree with breadcrumb (collapsible)** or **Classic: Profile / Task / Query tables**. Below the list there is a hint **Restart the application to apply changes** — the changes take effect after restarting the application.

  ![Model navigation](media/config/ui-navigation.png)

In all pick tables, the row under the mouse pointer is highlighted with a hover color that differs from the row selection color. Clicking anywhere on a row toggles its **Pick** checkbox; clicking the checkbox itself works as usual.

There are two modes available in the application interface: **View** and **Edit** data.

- In the **View** mode the data is displayed taking into account the hierarchical structure that is formed on the basis of the profiles. Each profile can contain several tasks, each of which can include several queries.  Each job is linked to a single connection, which allows you to perform multiple queries to the same data source.

![View](media/config/view-panel.png)

- In the **Edit** mode the user has the ability to create new objects, copy, delete and modify existing ones.

![Edit](media/config/edit-panel.png)

The application has functionality that allows you to create a profile using pre-created job templates, connections and requests, which are available in the interface **Settings** and **Templates**.

[Return to Table of Contents](#contents)

## Data collection

The application collects data from remote systems via the JDBC protocol, HTTP (Prometheus), JMX (JVM monitoring) or directly from the application (CPU, memory, swap and processes of this machine via the OS protocol). All data sources for which an appropriate JDBC driver is developed.

The logic for obtaining time series data depends on where the data is collected.

1. If the table data from the remote system is filled on the server, we choose the option **Collect data on the server** - set **Gather data sql** to **BY_SERVER_JDBC** value. The application tracks the pointer to the timestamp of the last selected record, then loads the data into the local database, that were added on the remote system.
2. The **Collect data on the client** option allows you to collect data from the remote system and store it locally, the timestamps are tracked by the application. Set **Gather data sql** to **BY_CLIENT_JDBC** (JDBC source), **BY_CLIENT_HTTP** (Prometheus), **BY_CLIENT_JMX** (JMX/JVM monitoring) or **BY_CLIENT_OS** (CPU, memory, swap and processes of this machine).

For JMX and OS queries the table columns and metrics are formed automatically based on the set of collected metrics. For JMX these are: used/committed/max heap memory, used/committed non-heap memory, the number of loaded/total loaded/unloaded classes, and the total garbage-collection count and time (GC count / GC time). For OS these are: total CPU load, the load of each core (cpuCore1..N), used/available/total memory (memUsed/memAvailable/memTotal), used/total swap (swapUsed/swapTotal), the process count (procCount), the top-5 processes by CPU and by memory (topCpuProc1..5, topMemProc1..5) and the aggregated procCpuMap/procMemMap maps.

The timestamps are tracked by a column with the data type **Timestamp**, which is defined in the settings by table. In the configuration interface, this setting is located in **Queries** -> **Metadata** -> **Timestamp drop-down list**.

[Return to Table of Contents](#contents)

## Data storage

Data storage in the application is implemented with the use of a specialized storage system of block-column type with compression **Dimension DB** (repositories [**GitFlic**](https://gitflic.ru/project/akardapolov/dimension-db) and [**GitHub**](https://github.com/akardapolov/dimension-db)).

DB settings are located in the **Queries** -> **Metadata** interface. The usual tables are supported and tables for storing time series data. Three types of column data storage are available: RAW, ENUM and HISTOGRAM. The types of column data storage types are determined in the settings at the table or block level (the **Global** or **Local** indexing setting). Local indexing on the block level is a function for automatically selecting the appropriate storage type for the block  based on data distribution. The storage type selection in this option is automatic. Data compression is supported. Settings for data compression and storage type selection are made dynamically.

[Return to Table of Contents](#contents)

## Templates for data collection

The **Templates** interface (opened from the main toolbar via the **Templates** button) displays data collection templates: a list of tasks grouped by connection type (JDBC, HTTP, JMX, OS) with type icons and template counts, plus a search field to filter by task name.

![Templates](media/template/template.png)

When a template is selected in the catalog, a preview is shown on the right:
- **Task** — task name, polling interval (poll timeout) and description;
- **Connection** — connection name, its type (JDBC/HTTP/JMX/OS) and URL;
- **Queries** — table of the template's queries with columns **Name** and **Gather Data Mode**;
- **Selected query: text & comment** — description and SQL text of the selected query from the list;
- **Metrics** — metrics table of the query with columns **Name**, **Is Default**, **X Axis**, **Y Axis**, **Group**, **Group Function**, **Chart Type**.

Clicking the **Load to Configuration ▶** button opens the **Edit template values** dialog, where parameters can be edited before loading the template into the configuration. The dialog consists of four sections:
- **Profile** (a new profile is created): profile name and description;
- **Task**: task name, polling interval (Poll timeout, sec) and description;
- **Connection**: connection type (JDBC/HTTP/JMX/OS), name, URL, as well as fields specific to each type (JDBC: Username, Password, Jar, Driver; HTTP: Method, Parse; JMX: Mode (Remote/Local JVM), Username, Password; OS: Mode (Remote SSH/Local machine), Username, Password). For JMX and OS in **Local JVM** / **Local machine** mode the URL field is not available;
- **Queries**: table of the template's queries with an **Edit** button to edit the name, description and SQL text of each query.

![Edit template values](media/template/template-edit.png)

At the bottom of the dialog a **Preview** (preview) is shown — a structure tree that will be added to the configuration: profile → task → connection → list of queries.

At the bottom of the dialog there is a status line that shows the validation results:
- **All good, ready to save** — all fields are valid;
- **N error(s), M warning(s) — fix before saving** — there are errors that must be fixed before saving (the **Save to Configuration** button is blocked);
- **N warning(s) — can be saved** — there are warnings, but saving is possible.

When trying to enter a name that already exists in the configuration, the system automatically suggests a unique variant (for example, `name_copied`), and a **Use "name_copied"** button appears next to the field to apply the suggested name. The automatic renaming happens after a short pause in the field.

After clicking **Save to Configuration**, the template is loaded into the configuration: a new profile, task, connection and queries are created (copies of the originals with new names and IDs). After successful loading a message **Template successfully loaded into configuration** appears.

Template integration is also built into the application's settings storage and selection system. In the **Configuration** dialog the **Task** and **Connection** tabs provide the **Configuration** and **Template** tabs, which show lists of the corresponding templates. In **Connection** there is also a **List of templates** with a **Copy from template** button, which allows copying connection parameters from a pre-created template into a new connection.

![Templates in configuration](media/template/template-profile.png)

![Templates in configuration](media/template/template-task.png)

[Return to Table of Contents](#contents)

## Data visualization

The application supports several ways to display data:

### **Workspace** Interface

* In real-time mode, data is visualized as it arrives. To display data in this mode, select the appropriate metric or query column in the **Real-time** interface. In the **Details** interface, you can choose **Count**, **Sum**, or **Average** functions. For numeric values, any of these functions can be selected; for string data, sum and average calculations are not available.

![Real-time](media/view/real-time.png)

* In historical view, data is displayed for a previous observation period. To do this, select a metric or query column and specify a range in the **History** interface; selecting **Custom** opens a range editor with separate **From** and **To** controls. Each control has a **Date** / **Time** switch for choosing a day in the calendar or setting hours and minutes with sliders; the selected value is shown next to the switch, and **Apply** commits the range. Below the controls, the range duration is shown in large **Days**, **Hours**, and **Minutes** blocks, each in its own color.

![History](media/view/history.png)

* Display of multidimensional data as a **Pivot** summary report with support for row and column totals.

![Stacked pivot](media/view/pivot.png)

### **Dashboard** Interface

In the **Dashboard** interface, data can be displayed in real-time while simultaneously tracking several selected metrics and columns from different profiles.

![Dashboard](media/view/dashboard.png)

If you need to view detailed information for a selected dimension, clicking the **Details** button will open an extended statistics window with history viewing capability.

![Dashboard details](media/view/dashboard-details.png)

### Value Axis Formatting

On all charts, values below 1000 on the value axis are displayed as-is, while larger values are abbreviated depending on the application language: `1.5K`, `1.3M`, `2.7B` for English and `1,5 тыс.`, `1,3 млн`, `2,7 млрд` for Russian. In the application settings (**Configuration** → **UI** → **Value**) you can disable abbreviation and enable a fixed value axis width so that plot areas are aligned across charts.

In the **Hide / Show Zones** section, each axis (**Y-axis**, **X-axis**) has separate options: **Label** hides the axis caption (for example, "Value"), and **Values** hides the numbers on the axis line while keeping the axis itself and the grid.

[Return to Table of Contents](#contents)

## Data analysis

In the detail view (by clicking on the graph), the graph of each selected dimension is divided into blocks: **Data**, **Anomaly** and **Forecast**. The **Data** block displays the graphs of the collected data for the selected range; the **Anomaly** and **Forecast** blocks show the results of the data analysis using the **Matrix Profile** and **ARIMA** algorithms as graphs. This interface view is displayed for each selected dimension.

For the **Anomaly** block, the available algorithms are shown at the top of the interface (in the screenshot, this is **STAMP**); on the left, all available dimension indicators are displayed. When a value is selected from the list, the user gets a **Matrix Profile** calculation graph, where *maxima* at the top of the graph are *anomalies in the data*, and *minima* at the bottom are *repeated values in the indicators*.

![Anomaly](media/analyze/anomaly-data.png)

For the **Forecast** block, the available algorithms are also shown at the top of the interface (in the screenshot, this is **ARIMA**); on the left, all available dimension indicators are displayed. When a value is selected from the list, the user gets a graph with data and forecast continuation values (dashed line).

![Forecast](media/analyze/forecast-data.png)

For each selected algorithm (for **Anomaly** and **Forecast**), you can manage its settings: the algorithm is chosen from the list at the top of the interface, and a **Settings** button opens the parameter table (**Key** / **Value**) - for example, **Window** for **STAMP**, or **Steps**, **Order of AR**, **Order of MA**, **Linear trend** for **ARIMA**.

![Settings anomaly](media/analyze/settings_anomaly.png) ![Settings forecast](media/analyze/settings_forecast.png)

[Return to Table of Contents](#contents)

## Reporting system

The application has a feature to create reports in PDF format.

### Report Parameter Configuration

To configure report parameters, select the appropriate profile, job, and query, then choose a metric or query column in the **Playground** interface and save the design profile.

![Playground](media/report/playground.png)

On the **Design** tab, select the saved profile, choose the required ranges, and create a report by clicking the **Report** button.

After the future report layout is displayed, you can edit the description, select any of the **Count**, **Sum**, or **Average** functions, arbitrary date ranges, hide the legend, and enable filtering.

![Design](media/report/design.png)

### Report generation

After the user has configured all necessary report parameters, they start the report generation process via the **Report** button.

### Viewing the report

The created PDF report is displayed on the **Report** tab, which is intended for report viewing. The report contains all data from the layout: graphs, tables, and comments.

![Report](media/report/report.png)

### Exporting a report

The user is given the opportunity to export the report in PDF format. To do this, use the **Save** button to select the directory to save the report file.

[Return to Table of Contents](#contents)

## Specialised Ad-hoc data queries

In the **Ad-Hoc** interface in the left part the list of **JDBC** connections is displayed, by clicking on the connection the information on tables and views used in different database schemes and catalogues is automatically collected, by clicking on each table in the upper part the interface is filled in which the metadata on the table (metrics names, data types for storing temporary metrics) is displayed. By selecting a metric and a column for storing time metrics, you can get a graph of the function for the given query as a result. It is possible to specify a date range (last day, week month or any date range on **Custom**).

By selecting the data range on the **Stacked** graph, the detail is displayed in the form of **Gantt** and **Pivot** graphs for the selected dependent main metric

![Ad-Hoc](media/adhoc/adhoc.png)

[Return to Table of Contents](#contents)

## Algorithm
```mermaid
sequenceDiagram
    participant User as User
    participant Program as Program
    participant Profile as Profile
    participant Task as Task
    participant Workspace as Workspace
    participant Metrics as Metrics
    participant Reporting as Reporting
    participant Adhoc as Ad-hoc Queries

    User->>Program: Launch
    User->>Profile: Create Profile
    alt Manual Mode
        User->>Task: Fill Out Task
        Task->>Task: Bind Connection
        Task->>Task: Specify Requests
    else Use Templates
        User->>Profile: Fill Profile Using Templates
    end
    User->>Workspace: Go to Profile
    Workspace->>Profile: Launch with Start Button
    User->>Metrics: View Metrics
    Metrics->>Metrics: Compare
    Metrics->>User: Launch Analysis / View History
    User->>Metrics: Select Metrics from Various Profiles
    User->>Reporting: Go to Reporting Tab
    Reporting->>User: Select Metrics for Report
    User->>Adhoc: Go to Ad-hoc Queries
    Adhoc->>User: Select Connection, Table/View
    Adhoc->>User: Display Data and Analyze
    User->>Program: Complete Program
```
[Return to Table of Contents](#contents)

## Application areas
1. monitoring of information systems, software and hardware systems and databases in real time;
2. assessment of the operation of software and hardware systems during load and stress testing, preparation of reports on testing results;
3. monitoring the parameters of Internet of things (IoT) devices;
4. solving problems of comprehensive monitoring of information security of systems with access to data sources via JDBC and HTTP API (Prometheus, JSON);
5. use of the application for training in courses related to data processing and analysis, which require quick setup of data collection from test systems, visualization with the possibility of advanced data analysis to demonstrate certain concepts, for example, for training system administrators, database administrators, developers and analysts;
6. diagnosing problems in the operation of complex systems that provide APIs for accessing monitoring data via JDBC and HTTP (Prometheus, JSON). For example, for detailed diagnostics of the operation of systems and their components in a heterogeneous environment, microservices in Java working with a database;
7. visualization and multidimensional analysis of collected time series data in a local database in real time, historical context and predictive analytics for various types of applications via JDBC and HTTP (Prometheus, JSON);
8. visualization and multidimensional analysis of time series data for tables and views in external databases Postgres, Oracle, Microsoft SQL Server, ClickHouse via the JDBC protocol without writing SQL (No-code mode);

[Вернуться в оглавление](#содержание)

## Screencast

|               | Screencast                                                                   |
|:--------------|:-----------------------------------------------------------------------------|
| Configuration | <a href="media/config/configuration.gif"  target="_blank">Configuration </a> |
| Workspace     | <a href="media/workspace/workspace.gif"  target="_blank">Workspace </a>      |
| Dashboard     | <a href="media/dashboard/dashboard.gif"  target="_blank">Dashboard </a>      |
| Report        | <a href="media/report/report.gif"  target="_blank">Report </a>               |   
| Ad-hoc        | <a href="media/adhoc/adhoc.gif"  target="_blank">Ad-hoc </a>                 |   

[Return to Table of Contents](#contents)

## Support
Created with support of ["Innovation Promotion Fund"](https://fasie.ru/).

[Return to Table of Contents](#contents)

## Contact
[@akardapolov](mailto:akardapolov@yandex.ru)

[Return to Table of Contents](#contents)
