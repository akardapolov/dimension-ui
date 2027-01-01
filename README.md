# Dimension UI

## Contents

- [Program description](#program-description)
  - [General information](#general-information)
  - [Application Areas](#application-areas)
  - [Minimum technical requirements](#minimum-technical-requirements)
  - [Getting started with the project](#getting-started-with-the-project)
    - [Building the Project](#building-the-project)
    - [Installation and configuration](#installation-and-configuration)
  - [Logical structure description](#description-of-the-logical-structure)
    - [Application architecture](#application-architecture)
    - [Algorithms](#algorithms)
      - [Z-normalized Euclidean distance](#z-normalized-Euclidean-distance)
    - [Program API](#program-api)
      - [Used methods](#methods-used)
      - [Input parameters](#input-parameters)
      - [Output parameters](#output-parameters)
    - [GUI](#gui)
      - [GUI sequence diagram](#gui-sequence-diagram)
      - [Configuration management](#configuration-management)
      - [Workspace Interface](#workspace-interface)
      - [Dashboard Interface](#dashboard-interface)
      - [Report Interface](#report-interface)
      - [Ad-hoc Interface](#ad-hoc-interface)
      - [Screencast](#screencast)
    - [Code use cases](#code-use-cases)
      - [Install LaF theme on application startup](#install-laf-theme-on-application-startup)
- [Download](#download)
- [Development](#development)
  - [CI/CD](#cicd)
- [Documentation](#documentation)
- [License](#license)
- [Contact](#contact)

## Program Description
**Dimension UI** is a desktop application designed to collect, store, visualize and analyze time series data.

### **Workspace**
![Workspace](docs/guides/user/media/workspace/workspace-short.gif)

### **Dashboard**
![Dashboard](docs/guides/user/media/dashboard/dashboard-short.gif)

### **Report**
![Report](docs/guides/user/media/report/report-short.gif)

### **Ad-hoc**
![Ad-hoc](docs/guides/user/media/adhoc/adhoc-short.gif)

### General Information

Key Features of **Dimension UI**:

| № | Feature                                  | Description                                                                                                                                                                                                                |
|---|------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 1 | **Real-time Data Collection & Analysis** | Data is collected in real time, enabling users to monitor metrics online, analyze responses to various impacts, review historical data, and perform comparative analysis with other indicators                             |
| 2 | **Flexible Data Collection Profiles**    | Rapid configuration of data collection profiles — particularly useful when speed is critical, allowing users to quickly gather specialized statistical data for detailed evaluation of system or component characteristics |
| 3 | **Local Storage in Dimension-DB**        | Block-columnar database with built-in data compression and deduplication. Project repositories on [GitHub](https://github.com/akardapolov/dimension-db)                                                                    |
| 4 | **Advanced Time-Series Data Mining**     | Built-in support for [Matrix Profile](https://www.cs.ucr.edu/~eamonn/MatrixProfile.html) and ARIMA algorithms for advanced time-series analysis and predictive analytics                                                   |
| 5 | **No-code DB Exploration**               | Ad-hoc data visualization from external databases via JDBC with automatic SQL query generation. Both time-series and regular table data supported                                                                          |
| 6 | **Dashboard System**                     | Displaying metrics from multiple sources in a single interface. Quick access to metrics simplifies workflows when reviewing large volumes of analytical data                                                               |
| 7 | **Built-in Reporting System**            | Generating PDF reports based on collected data for further analysis                                                                                                                                                        |
| 8 | **JVM Monitoring via JMX**                | Built-in JMX collector for this application JVM (local mode) and remote JVMs: heap, non-heap, classloading and GC metrics without external agents                                                                         |
| 9 | **OS Monitoring**                         | Built-in OS statistics collector for the local machine (OSHI, no external agents): CPU load per core, memory, swap usage, top processes by CPU and memory, and per-process map columns (`procCpuMap` — hundredths of a percent, `procMemMap` — MB, aggregated by process name, template «OS local - All»); remote collection over SSH is planned |

[Return to Contents](#Contents)

### Application Areas

| № | Application Area              | Description                                                                                                                                                                                    |
|---|-------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 1 | **Real-time Monitoring**      | Monitoring information systems, hardware/software systems, and databases in real time                                                                                                          |
| 2 | **Load & Stress Testing**     | Evaluation of hardware and software systems during load and stress testing, preparation of reports based on testing results                                                                    |
| 3 | **IoT Monitoring**            | Monitoring the parameters of the Internet of Things (IoT) devices                                                                                                                              |
| 4 | **Information Security**      | Complex monitoring of information security of systems with access to data sources via JDBC and HTTP API (Prometheus, JSON)                                                                     |
| 5 | **Education & Training**      | Training in courses related to data processing and analysis: quick setup of data collection, visualization and advanced data analysis for system administrators, DBAs, developers and analysts |
| 6 | **Diagnostics**               | Diagnostics of problems in complex systems providing APIs via JDBC and HTTP (Prometheus, JSON), including heterogeneous environments and Java microservices                                    |
| 7 | **Multidimensional Analysis** | Analysis and visualization of time-series data (real-time and historical), including predictive analytics via JDBC and HTTP (Prometheus, JSON)                                                 |
| 8 | **No-code DB Exploration**    | Direct JDBC connection to external databases to explore time-series data in tables and views with automated SQL generation                                                                     |

## Supported Databases for Direct JDBC Connection (No-code Mode)

| No. | Database             | Type       |
|-----|----------------------|------------|
| 1   | PostgreSQL           | relational |
| 2   | Oracle               | relational |
| 3   | Microsoft SQL Server | relational |
| 4   | MySQL                | relational |
| 5   | ClickHouse           | analytical |
| 6   | Firebird             | relational |
| 7   | SQLite               | relational |
| 8   | DuckDB               | analytical |

[Return to Contents](#Contents)

## Minimum technical requirements
**Dimension UI** is compatible with Java 25+ and comes with a small set of dependencies.

### Hardware requirements

Table 1. Hardware requirements

| Parameter        | Description                                                                                                                        |
|:-----------------|:-----------------------------------------------------------------------------------------------------------------------------------|
| CPU and RAM      | Processor with a frequency of at least 500 MHz and a memory capacity of at least 250 MB, depending on the volume of processed data |
| CPU architecture | Intel 64-bit (x86_64), AMD 64-bit (x86_64), Arm 64-bit (aarch64)                                                                   |
| Disk             | Disk size depending on the volume of processed data                                                                                |

### Software requirements

Table 2. Software requirements

| Software     | Requirements           | Link                                                        |
|:-------------|:-----------------------|:------------------------------------------------------------|
| Java         | Java version 25+       | [Java](https://www.oracle.com/java/)                        |
| Maven        | Latest current version | [Maven](https://maven.apache.org/)                          |
| Git          | Latest current version | [Git](https://git-scm.com/)                                 |
| Dimension-DB | Latest current version | [Dimension-DB](https://github.com/akardapolov/dimension-db) |
| Dimension-DI | Latest current version | [Dimension-DI](https://github.com/akardapolov/dimension-di) |
| Dimension-TT | Latest current version | [Dimension-TT](https://github.com/akardapolov/dimension-tt) |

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

### Description of the logical structure

#### Application Architecture

![Application Architecture](docs/guides/user/media/schema.png)

[Back to Contents](#Contents)

#### Algorithms
The application interface provides the ability to analyze time series data in terms of anomaly detection, motif discovery, and forecasting;

For anomaly detection and motif discovery, the [Matrix profile](https://www.cs.ucr.edu/~eamonn/MatrixProfile.html) algorithm family is used, which uses the [Z-normalized Euclidean distance](#z-normalized-euclidean-distance) to compare time series ranges.

##### Z-normalized Euclidean distance
Euclidean distance is a way of measuring the distance between two points in space, which can be represented as a straight line between these two points. In the context of data, this helps us understand how close two data sets or two point features are to each other.

"Z-normalization" is a standardization process, and its goal is to transform all of our data so that the mean is 0 and the standard deviation is 1. It's like translating all data into a common language, so that any values ​​can be easily compared, without being affected by the scale or spread of the original values.

When we put this together, the Z-normalized Euclidean distance allows us to compare the Euclidean distance between data sets that have been normalized to a standard form. This way, we can be sure that we are comparing a distance that is independent of the original scales of the data.

This distance is often used in machine learning and statistics, for example for time series analysis or data clustering, where it is important to compare the "shape" of the data rather than the "size".

[Back to Contents](#Contents)

#### Program API
The Dimension UI program API provides an interface for loading data through JDBC and HTTP, visualizing it, and performing analysis.

##### Methods Used

| Method              | Description                                                                                                  | GUI                                                                  |
|---------------------|--------------------------------------------------------------------------------------------------------------|----------------------------------------------------------------------|
| **JDBC Connection** | Connecting to databases (PostgreSQL, Oracle, etc.) to collect data.                                          | [🔍 Preview](docs/guides/user/media/config/connection.png)           |
| **HTTP Requests**   | Requesting data through APIs (Prometheus) to collect metrics.                                                | [🔍 Preview](docs/guides/user/media/config/connection-http.png)      |
| **Data Analysis**   | Applying algorithms (Matrix Profile, ARIMA) to detect anomalies, patterns in data, and predictive analytics. | [🔍 Preview](docs/guides/user/media/workspace/workspace-analyze.png) |
| **Visualization**   | Generating charts and graphs based on retrieved data.                                                        | [🔍 Preview](docs/guides/user/media/workspace/workspace-data.png)    |

##### Input Parameters

| Parameter            | Description                                                                                                    | GUI                                                                 |
|----------------------|----------------------------------------------------------------------------------------------------------------|---------------------------------------------------------------------|
| **JDBC URL**         | Database connection string (e.g., `jdbc:postgresql://localhost:5432/mydb`)                                     | [🔍 Preview](docs/guides/user/media/config/connection.png)          |
| **HTTP Endpoint**    | Prometheus API URL (e.g., `http://localhost:9090/api/v1/query`)                                                | [🔍 Preview](docs/guides/user/media/config/connection-http.png)     |
| **SQL Query**        | Table name, SQL query, or metric name (e.g., `cpu_usage`)                                                      | [🔍 Preview](docs/guides/user/media/config/query-main.png)          |
| **Table Column**     | Table column for data visualization, grouping type, chart format                                               | [🔍 Preview](docs/guides/user/media/workspace/workspace-column.png) |
| **Time Range**       | Data interval for analysis (start/end date)                                                                    | [🔍 Preview](docs/guides/user/media/workspace/workspace-range.png)  |

##### Output Parameters

| Parameter             | Description                                                   | GUI                                                                              |
|-----------------------|---------------------------------------------------------------|----------------------------------------------------------------------------------|
| **Stacked Chart**     | Time series chart with multiple metrics (strings and numbers) | [🔍 Preview](docs/guides/user/media/workspace/workspace-stacked.png)             |
| **Linear Chart**      | Time series chart for displaying numerical data only          | [🔍 Preview](docs/guides/user/media/workspace/workspace-linear.png)              |
| **Gantt Chart**       | Gantt charts for visualizing data distribution                | [🔍 Preview](docs/guides/user/media/workspace/workspace-stacked-gantt.png)       |
| **Gantt Pivot Chart** | Pivot tables visualized using Gantt charts                    | [🔍 Preview](docs/guides/user/media/workspace/workspace-stacked-gantt-pivot.png) |
| **Data Tables**       | Data representation in tabular format                         | [🔍 Preview](docs/guides/user/media/workspace/workspace-stacked-raw.png)         |
| **Anomalies**         | Chart of detected anomalies and patterns in data              | [🔍 Preview](docs/guides/user/media/workspace/workspace-analyze-anomaly.png)     |
| **Forecast**          | Predictive analytics based on data                            | [🔍 Preview](docs/guides/user/media/workspace/workspace-analyze-forecast.png)    |
| **Report**            | Data visualizations as PDF reports                            | [🔍 Preview](docs/guides/user/media/report/report.png)                           |

[Back to Contents](#Contents)

#### GUI

##### GUI sequence diagram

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

##### Configuration Management
- **Editing and Viewing**: The interface provides capabilities for viewing and editing profiles and tasks, simplifying the management of complex configurations.
- **Pick Table Interaction**: In all pick tables, the row under the mouse pointer is highlighted with a hover color distinct from the selection color; clicking anywhere on a row toggles its **Pick** checkbox.
- **Data Collection**: Users can easily set data collection parameters through intuitive forms, where they can select data sources and configure query parameters.
- **Storage Settings**: The GUI allows configuring local data storage settings. The software enables selecting storage formats and compression options, optimizing disk space usage.
- **Template System**: The GUI lets users quickly create profiles based on existing templates, reducing setup time and accelerating system onboarding.

[🔍 Preview](docs/guides/user/media/workspace/workspace-stacked.png)
[🔍 Preview](docs/guides/user/media/config/profile.png)  
[🔍 Preview](docs/guides/user/media/config/task.png)  
[🔍 Preview](docs/guides/user/media/config/connection.png)  
[🔍 Preview](docs/guides/user/media/config/query-main.png)  
[🔍 Preview](docs/guides/user/media/config/query-metadata.png)  
[🔍 Preview](docs/guides/user/media/config/query-metrics.png)  
[🔍 Preview](docs/guides/user/media/template/template.png)  

[Back to Contents](#Contents)

##### Workspace Interface
- **Data Representation**: The interface enables seamless data interaction through visual elements, allowing users to explore local database content via various graphical representations.
- **Visualization Tools**: The GUI supports multiple visualization types, such as stacked and linear time-series charts, Gantt diagrams, and tabular data views, enhancing data analysis.
- **Data Analysis Interface**: Users can perform advanced time-series analysis using algorithms like [Matrix Profile](https://www.cs.ucr.edu/~eamonn/MatrixProfile.html), visualizing results to highlight anomalies or trends.
- **Custom History Range**: Selecting **Custom** opens From/To editors. Each editor switches between **Date** and **Time**: the Date mode selects a single day in an inline calendar, and the Time mode selects hours and minutes with sliders and live value labels. **Apply** commits the configured range; below the editors a large color-coded summary shows the range as **Days**, **Hours**, and **Minutes**.
- **Auto Detail Mode**: After a range is selected on a Realtime chart, the chart's **Action** popup contains an **Auto mode** option: the selected range is recomputed strictly after each chart update, with both its begin and end anchored to the actual data — the whole range shifts by the same amount the chart's time axis advances (the selection width is preserved). Selecting tight to the right edge keeps the range showing the latest collected data (newest batches on top in Raw, on the right in Breakdown, and the same in Top), counting exactly what has actually been loaded. The Action button shows a ⟳ marker while auto mode is enabled (similar to the filter marker).
- **Auto Detail Partial Refresh**: in auto mode the detail tabs are updated in place instead of the whole view being rebuilt: the open tab, column selection, split-pane dividers, and function choice stay intact. Top and Pivot reload only the dimension data area (the selected dimension's table in Top, the selected dimension's pivot table in Pivot), the Breakdown tab reloads the chart data in place without recreating the charts or grid (scroll position and card collapse state are preserved), while already-initialized Raw and Percentiles tabs have their content rebuilt with the shifted window.
- **Pivot State Persistence**: in the detail **Pivot** tab, the selected dimension and function (Count by Row / Sum by Row / Sum Total) are remembered per chart and restored on auto refresh and when the detail view is reopened — rebuilding the tabs no longer resets the selection. For non-numeric dimensions the existing rule still applies on restore: Sum functions are unavailable and Count is used.
- **Raw Detail Mode**: The chart's **Action** popup also contains a **Raw** mode selector with two options: **Table** (default) and **Aggregated**. **Table** shows the classic searchable raw table. **Aggregated** groups the raw data by collector batches, and each batch has a **Raw** section that lazily loads that batch's raw rows.
- **Breakdown Detail Mode**: the chart's **Action** popup contains a **Breakdown** section with two display modes. **Full** is the classic view: each dimension card carries its own settings block (Group, Range, Legend, Filter, Action, Details) above the chart. **Short** (default) shows only the chart area per dimension, arranged in a grid whose width always fits the view (no horizontal scrolling); the grid always spans at least two rows (the column count is capped so charts never line up in a single row), and the column count is selectable between 2, 3, or 5 (3 by default). In Short mode the per-chart settings live off the panel entirely: a right click on a chart opens its settings directly in a floating vertical form, and a single left click on a chart opens its detail dialog. Card collapse (**Collapse all** / **Expand all** on the Dashboard panel, or manually via a card header) also works in Short mode, and the collapse state — all cards or only some of them — is preserved when the Breakdown refreshes.
- **Aggregated Raw View (Collector Batches)**: In aggregated mode the detail Raw tab shows a batch view: dimension column names are displayed once in a shared header at the top, and all columns always fill the full width — every marked dimension column is visible at once, with no horizontal scrolling. Below the header is the list of collector batches (newest first, clipped to the selected range), each batch compact in two lines: the collection time (with the row count; the node expands to that batch's raw rows) and a row of horizontal Gantt distribution bars where segment widths are proportional to value shares, aligned under the shared header, with thin grid lines separating rows and columns. Percentages are drawn inside the major segments, and hovering a segment shows the value key and its percentage as a tooltip. Count values are colored by series, Avg/Sum rows use the same single series color as the chart and Top. The batch view is available in Realtime and History detail views.

[🔍 Preview](docs/guides/user/media/workspace/workspace-stacked.png)  
[🔍 Preview](docs/guides/user/media/workspace/workspace-linear.png)  
[🔍 Preview](docs/guides/user/media/workspace/workspace-analyze-anomaly.png)  
[🔍 Preview](docs/guides/user/media/workspace/workspace-analyze-forecast.png)  

[Back to Contents](#Contents)

##### Dashboard Interface
- **Control Panel**: Allows users to create and customize dashboards for real-time metric display, providing quick access to critical data.
- **Filtering**: Every Dashboard chart has a Filter panel covering all non-timestamp dimensions. When a chart has many series, the series choice is made through Filter instead of a separate quick-select table; the selected series are checked and shown as the active filter, Filter opens on the dimension with selected values, Activity bars use the series colors, and an active filter is marked by a funnel icon next to the Filter title.
- **Range Selection**: Range selection on charts is disabled in Dashboard, Preview and Breakdown. Selecting or clicking a chart area highlights the Details button and shows a localized tooltip explaining that the Details button must be used to drill down; the Breakdown tab includes a Details button as well.
- **Chart Sizing**: In Configuration → UI → Chart → Size the single-chart card height is configured in pixels, while cards with a detail panel use a configurable percentage split between chart and detail and still fill the visible area automatically.
- **Percentiles Tab**: The History detail view (BerkeleyDB tables only) includes a "Percentiles" tab loaded on demand. The top chart repeats the selected group function (Sum/Avg/Count) in the same unit as the main chart: Sum and Count are divided by the bucket length in the metric's normalization unit (per second by default), while Avg stays raw; the bottom chart shows Mean and P50/P90/P95/P99, over raw values for Sum/Avg and over per-bucket rates for Count, and empty buckets are drawn as gaps. For Sum and Avg, percentiles are computed over raw column values per time bucket. For Count, a class is chosen from a filter strip across the top of the tab: by default every class is selected, clicking a class keeps only it, and clicking it again returns to the full selection (buttons are sized by each class's share of the total row count, so with many classes the shares sum to at most 100%); Mean/percentiles are computed with a centered window over per-bucket rates (zeros included), so the lines sit under the event instead of trailing behind it; the window is set in seconds and shown both as a duration and in buckets. The window spinner, its hint and the tab notes are packed into a popup form opened by the "Settings" button in the top-right corner of the tab; the note appears as a compact light-yellow card. Hovering a legend item makes the matching chart line bold. Lines are not drawn until the window holds at least 20 buckets, and each percentile is drawn only when its sample is large enough to resolve it (P50/P90/P95/P99 need 2/10/20/100 buckets or values), otherwise the line would just repeat the maximum. The selected class is highlighted on the main chart.

[🔍 Preview](docs/guides/user/media/dashboard/dashboard-short.png)  
[🔍 Preview](docs/guides/user/media/dashboard/dashboard-full.png)  

[Back to Contents](#Contents)

##### Report Interface
- **Report Design Tools**: The GUI enables configuring report generation interfaces. Users can select data, format, and layout to create export-ready PDF reports.

[🔍 Preview](docs/guides/user/media/report/report.png)  
[🔍 Preview](docs/guides/user/media/report/design.png)  

[Back to Contents](#Contents)

##### Ad-hoc Interface
- **External Database Visualization**: The GUI lets users quickly access time-series data directly from external systems via JDBC.
- **No-code Approach**: Visualize time-series data using auto-generated SQL queries to data sources (working with denormalized data schema).

[🔍 Preview](docs/guides/user/media/adhoc/ad-hoc-visualize.png)  
[🔍 Preview](docs/guides/user/media/adhoc/ad-hoc-analyze.png)  

[Back to Contents](#Contents)

## Screencast

|               | Screencast                                                                                     |
|:--------------|:-----------------------------------------------------------------------------------------------|
| Configuration | [🔍 Configuration](docs/guides/user/media/config/configuration.gif)                            |
| Workspace     | [🔍 Workspace](docs/guides/user/media/workspace/workspace.gif)                                 |
| Dashboard     | [🔍 Dashboard](docs/guides/user/media/dashboard/dashboard.gif)                                 |
| Dashboard     | [🔍 Dashboard Realtime Filter](docs/guides/user/media/dashboard/dashboard-realtime-filter.gif) |
| Dashboard     | [🔍 Dashboard History Filter](docs/guides/user/media/dashboard/dashboard-history-filter.gif)   |
| Report        | [🔍 Report](docs/guides/user/media/report/report.gif)                                          |
| Ad-hoc        | [🔍 Ad-hoc](docs/guides/user/media/adhoc/adhoc.gif)                                            |
| Ad-hoc        | [🔍 Ad-hoc filter](docs/guides/user/media/adhoc/adhoc-filter.gif)                              |

[Back to Contents](#Contents)

### Code Use Cases

#### Install LaF theme on application startup

To set the application theme, you must use the LaF parameter in the Java Virtual Machine settings (VM options). This allows you to choose between dark, light, or default themes.

Supported parameters:

- -DLaF=dark — to set the dark theme.
- -DLaF=light — to set the light theme.
- -DLaF=default — to use the default theme.

When running the application via the command line, the LaF parameter is specified as follows:

```shell
%JAVA_EXE% -Xmx1024m -DLaF=dark -Dfile.encoding=UTF8 -jar desktop-1.0-SNAPSHOT-jar-with-dependencies.jar
```

For more details, see the [Installation and Configuration](#installation-and-configuration) section

## Download
- Building and installing DBase from source codes to a local Maven repository is described in the [Building the Project](#building-the-project) section.

[Back to Contents](#Contents)

## Development
- If you find an error in the code or have suggestions for improvement, create a ticket;
- Before starting work, you need to check the project build and successful completion of unit tests according to the instructions in the [Project build](#building-the-project) section;

### CI/CD

To use CI/CD use Gitea Actions:

1. Install gitea 1.20 using [Docker](https://docs.gitea.com/next/installation/install-with-docker);
2. Add additional configurations in app.ini to enable [Actions](https://blog.gitea.io/2022/12/feature-preview-gitea-actions/);
3. Install gitea [runner](https://gitea.com/gitea/act_runner) follow this [guide](https://blog.gitea.io/2022/12/feature-preview-gitea-actions/);
4. Use [Docker compose file](docs/docker/docker-compose.yml);
5. Create pipeline in [build.yaml](.gitea/workflows/build.yaml).

[Return to Contents](#contents)

## Documentation

| EN                                              | RU                                                            |
|:------------------------------------------------|:--------------------------------------------------------------|
| [README in English](README.md)                  | [README на русском](README-RU.md)                             |
| [User guide](docs/guides/user/user-guide-en.md) | [Руководство пользователя](docs/guides/user/user-guide-ru.md) |

[Return to Contents](#contents)

## License

[![License](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](https://opensource.org/licenses/Apache-2.0)
Code released under the Apache License Version 2.0

[Return to Contents](#contents)

## Support

Created with support of ["Innovation Promotion Fund"](https://fasie.ru/).

[Return to Contents](#contents)

## Contact
Created by [@akardapolov](mailto:akardapolov@yandex.ru)

[Return to Contents](#contents)
