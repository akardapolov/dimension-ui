package ru.dimension.ui.component.chart;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.log4j.Log4j2;
import ru.dimension.db.exception.BeginEndWrongOrderException;
import ru.dimension.db.exception.SqlColMetadataException;
import ru.dimension.db.model.output.BlockKeyTail;
import ru.dimension.db.model.profile.CProfile;
import ru.dimension.ui.model.data.RangeBatchSize;
import ru.dimension.ui.model.config.Metric;
import ru.dimension.ui.model.info.gui.ChartInfo;

@Log4j2
public class ChartDataLoader implements HelperChart {

  protected final Metric metric;
  protected final ChartInfo chartInfo;
  private final StackedChart stackedChart;
  private final FunctionDataHandler dataHandler;
  private boolean isRealTime;

  @Setter
  private double range;
  @Setter
  private int batchSize;

  @Getter
  private final Set<String> series;

  private final Deque<BlockKeyTail> blockKeyTailsDeque = new ArrayDeque<>();

  private List<BlockKeyTail> prevBatch = new ArrayList<>();

  @Getter
  @Setter
  private long clientBegin;

  @Setter
  private Map<CProfile, LinkedHashSet<String>> topMapSelected;

  public ChartDataLoader(Metric metric,
                         ChartInfo chartInfo,
                         StackedChart stackedChart,
                         FunctionDataHandler dataHandler,
                         boolean isRealTime) {
    this(metric, chartInfo, stackedChart, dataHandler, isRealTime, null);
  }

  public ChartDataLoader(Metric metric,
                         ChartInfo chartInfo,
                         StackedChart stackedChart,
                         FunctionDataHandler dataHandler,
                         boolean isRealTime,
                         Map<CProfile, LinkedHashSet<String>> topMapSelected) {
    this.metric = metric;
    this.chartInfo = chartInfo;
    this.stackedChart = stackedChart;
    this.dataHandler = dataHandler;
    this.isRealTime = isRealTime;
    this.topMapSelected = topMapSelected;

    this.series = Collections.synchronizedSet(new LinkedHashSet<>());

    RangeBatchSize rangeBatchSize = getRangeBatchSize(chartInfo, isRealTime);
    this.batchSize = rangeBatchSize.getBatchSize();
    this.range = rangeBatchSize.getRange();
  }

  public void setSeries(Collection<String> seriesCollection) {
    this.series.clear();
    this.series.addAll(seriesCollection);
  }

  public void loadDataFromBdbToDeque(List<BlockKeyTail> blockKeyTails) {
    blockKeyTailsDeque.addAll(blockKeyTails);
  }

  public void clearBlockKeyTailsDeque() {
    blockKeyTailsDeque.clear();
  }

  public void reset(long newClientBegin) {
    blockKeyTailsDeque.clear();
    prevBatch = new ArrayList<>();
    this.clientBegin = newClientBegin;
  }

  public void loadDataFromDequeToChart(long beginRange,
                                       long endRange)
      throws BeginEndWrongOrderException, SqlColMetadataException {
    try {
      doLoadDataFromDequeToChart(beginRange, endRange);
    } catch (RuntimeException | BeginEndWrongOrderException | SqlColMetadataException e) {
      blockKeyTailsDeque.clear();
      prevBatch = new ArrayList<>();
      throw e;
    }
  }

  private void doLoadDataFromDequeToChart(long beginRange,
                                          long endRange)
      throws BeginEndWrongOrderException, SqlColMetadataException {

    double k = getK(range, chartInfo);

    if (!isRealTime) {
      k = HelperChart.calculateK(range, metric.getNormFunction());
    }

    if (beginRange > endRange) {
      return;
    }

    // Fill if empty blockKeyTailsDeque
    if (blockKeyTailsDeque.isEmpty()) {
      if ((endRange - beginRange) > (range * GAP)) {
        fillEmptyChartLocal(beginRange, endRange);
      }
      return;
    }

    // Check first element
    BlockKeyTail blockKeyTailFirst = blockKeyTailsDeque.getFirst();
    long firstDelta = blockKeyTailFirst.getKey() - beginRange;

    BlockKeyTail blockKeyTailLast = blockKeyTailsDeque.getLast();
    long lastDelta = endRange - blockKeyTailLast.getKey();

    dataHandler.fillSeriesData(beginRange, endRange, series);

    // Fill first gap up to first and last elements
    if (firstDelta > (range * GAP)) {
      fillEmptyChartLocal(beginRange, blockKeyTailFirst.getKey());
    }

    if (lastDelta > (range * GAP)) {
      fillEmptyChartLocal(blockKeyTailLast.getTail(), endRange);
    }

    // Iterate over deque by batch size and clear using poll primitive
    List<BlockKeyTail> nextBatch;

    int totalElements = blockKeyTailsDeque.size();
    for (int start = 0; start < totalElements; start += batchSize) {
      List<BlockKeyTail> currBatch = new ArrayList<>();

      // Get current batch
      for (int i = 0; i < batchSize && !blockKeyTailsDeque.isEmpty(); i++) {
        currBatch.add(blockKeyTailsDeque.pollFirst());
      }

      // Save the nextBatch
      nextBatch = new ArrayList<>(getNextBatch(totalElements, start));

      // Process the current batch
      if (currBatch.size() == batchSize) {
        if (!prevBatch.isEmpty()) {
          long prevCurrDelta = currBatch.getFirst().getKey() - prevBatch.getLast().getTail();
          if (prevCurrDelta > (range * GAP)) {
            fillEmptyChartLocal(prevBatch.getLast().getTail(), currBatch.getFirst().getKey());
          }
        } else {
          long beginRangeCurrDelta = currBatch.getFirst().getKey() - beginRange;
          if (beginRangeCurrDelta > (range * GAP)) {
            fillEmptyChartLocal(beginRange, currBatch.getFirst().getKey());
          }
        }

        // Handle gaps between BlockKeyTail items within currBatch
        for (int i = 1; i < currBatch.size(); i++) {
          long currDelta = currBatch.get(i).getKey() - currBatch.get(i-1).getTail();
          if (currDelta > (range * GAP)) {
            // Fill gap between current item and previous item
            fillEmptyChartLocal(currBatch.get(i-1).getTail(), currBatch.get(i).getKey());

            // Process the previous item
            if (topMapSelected != null) {
              dataHandler.handleFunction(currBatch.get(i-1).getKey(),
                                         currBatch.get(i-1).getTail(),
                                         k, series,
                                         topMapSelected,
                                         stackedChart);
            } else {
              dataHandler.handleFunction(currBatch.get(i-1).getKey(),
                                         currBatch.get(i-1).getTail(),
                                         true, currBatch.get(i-1).getTail(), k, series, stackedChart);
            }

            // Process the current item
            if (topMapSelected != null) {
              dataHandler.handleFunction(currBatch.get(i).getKey(),
                                         currBatch.get(i).getTail(),
                                         k, series,
                                         topMapSelected,
                                         stackedChart);
            } else {
              dataHandler.handleFunction(currBatch.get(i).getKey(),
                                         currBatch.get(i).getTail(),
                                         true, currBatch.get(i).getKey(), k, series, stackedChart);
            }
          }
        }

        long overallDelta = currBatch.getLast().getTail() - currBatch.getFirst().getKey();
        if (overallDelta > (range * GAP)) {
          fillEmptyChartLocal(currBatch.getFirst().getKey(), currBatch.getLast().getKey());

          if (topMapSelected != null) {
            dataHandler.handleFunction(currBatch.getFirst().getKey(),
                                       currBatch.getFirst().getTail(),
                                       k, series,
                                       topMapSelected,
                                       stackedChart);
            dataHandler.handleFunction(currBatch.getLast().getKey(),
                                       currBatch.getLast().getTail(),
                                       k, series,
                                       topMapSelected,
                                       stackedChart);
          } else {
            dataHandler.handleFunction(currBatch.getFirst().getKey(),
                                       currBatch.getFirst().getTail(),
                                       true, currBatch.getFirst().getTail(), k, series, stackedChart);
            dataHandler.handleFunction(currBatch.getLast().getKey(),
                                       currBatch.getLast().getTail(),
                                       true, currBatch.getLast().getKey(), k, series, stackedChart);
          }
        } else {
          if (topMapSelected != null) {
            dataHandler.handleFunction(currBatch.getFirst().getKey(),
                                       currBatch.getLast().getTail(),
                                       k, series,
                                       topMapSelected,
                                       stackedChart);
          } else {
            dataHandler.handleFunction(currBatch.getFirst().getKey(),
                                       currBatch.getLast().getTail(),
                                       true, currBatch.getLast().getTail(), k, series, stackedChart);
          }
        }
      } else { // currBatch.size() != batchSize
        if (nextBatch.isEmpty() & currBatch.size() == 0) {
          fillEmptyChartLocal(prevBatch.isEmpty() ? beginRange : prevBatch.getLast().getTail(), endRange);
        }

        if (currBatch.size() != 0) {
          if (!prevBatch.isEmpty() & nextBatch.isEmpty()) {
            log.warn("Wait the next cycle when data will be loading");
            long prevCurrDelta = prevBatch.getLast().getTail() - currBatch.getFirst().getKey();
            if (prevCurrDelta > (range * GAP)) {
              fillEmptyChartLocal(prevBatch.getLast().getTail(), currBatch.getFirst().getKey());
            }
          }
          if (prevBatch.isEmpty() & nextBatch.isEmpty()) {
            log.warn("Wait the next cycle when data will be loading");
            long endRangeCurrDelta = endRange - currBatch.getLast().getTail();
            if (endRangeCurrDelta > (range * GAP)) {
              fillEmptyChartLocal(currBatch.getLast().getTail(), endRange);
            }
          }

          if (!prevBatch.isEmpty() & prevBatch.size() < batchSize) {

            int total = prevBatch.size() + currBatch.size();

            Deque<BlockKeyTail> deque = new ArrayDeque<>();
            deque.addAll(prevBatch);
            deque.addAll(currBatch);

            for (int startL = 0; startL < total; startL += batchSize) {
              List<BlockKeyTail> currentBatch = new ArrayList<>();

              // Get current batch
              for (int i = 0; i < batchSize && !deque.isEmpty(); i++) {
                currentBatch.add(deque.pollFirst());
              }

              if (currentBatch.size() == batchSize) {
                if (topMapSelected != null) {
                  dataHandler.handleFunction(currentBatch.getFirst().getKey(),
                                             currentBatch.getLast().getTail(),
                                             k, series,
                                             topMapSelected,
                                             stackedChart);
                } else {
                  dataHandler.handleFunction(currentBatch.getFirst().getKey(),
                                             currentBatch.getLast().getTail(),
                                             true, currentBatch.getLast().getTail(), k, series, stackedChart);
                }
              }
              currBatch.clear();
              currBatch.addAll(currentBatch);
            }
          }

          // Set clientBegin to the next range
          for (BlockKeyTail blockKeyTail : currBatch) {
            clientBegin = blockKeyTail.getTail() + 1;
          }

        }
      }

      prevBatch = new ArrayList<>(currBatch);
    }

    if (isRealTime) {
      stackedChart.deleteAllSeriesData(chartInfo.getRangeRealtime().getMinutes());
    }
  }

  private List<BlockKeyTail> getNextBatch(int totalElements,
                                          int start) {
    List<BlockKeyTail> nextBatch = new ArrayList<>();
    if (start + batchSize < totalElements) {
      nextBatch = new ArrayList<>();
      int peekLimit = 0;
      for (BlockKeyTail blockKeyTail : blockKeyTailsDeque) {
        if (peekLimit < batchSize) {
          nextBatch.add(blockKeyTail);
          peekLimit++;
        } else {
          break;
        }
      }
    }

    return nextBatch;
  }

  private void fillEmptyChartLocal(long beginRange,
                                   long endRange) {
    long step = Math.max(1L, Math.round(range));
    for (long dtBegin = beginRange + 1; dtBegin <= endRange; dtBegin += step) {
      long dtEnd = dtBegin + step - 1;
      if (!fillEmptyChart(dtBegin, dtEnd)) {
        return;
      }
    }
  }

  protected boolean fillEmptyChart(long beginRange,
                                   long endRange) {
    if (beginRange > endRange) {
      return addZeroPoint(beginRange);
    }

    long step = Math.max(1L, Math.round(range));
    for (long x = beginRange; x <= endRange; x += step) {
      if (!addZeroPoint(x)) {
        return false;
      }
    }
    return true;
  }

  private boolean addZeroPoint(long x) {
    for (String seriesName : new ArrayList<>(series)) {
      try {
        stackedChart.addSeriesValue(x, 0.0, seriesName);
      } catch (Exception exception) {
        log.error("addSeriesValue failed: x={}, series={}", x, seriesName, exception);
        return false;
      }
    }
    return true;
  }
}