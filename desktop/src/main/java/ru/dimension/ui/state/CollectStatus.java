package ru.dimension.ui.state;

import lombok.Builder;

@Builder
public record CollectStatus(CollectState state,
                            long lastDataTs,
                            long lagMs,
                            long typicalIntervalMs,
                            long lastTickTs,
                            long periodMs,
                            String message) {

  public static CollectStatus ok() {
    return CollectStatus.builder()
        .state(CollectState.OK)
        .lastDataTs(0L)
        .lagMs(0L)
        .typicalIntervalMs(0L)
        .lastTickTs(0L)
        .periodMs(0L)
        .message("")
        .build();
  }
}
