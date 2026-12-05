package ru.dimension.ui.component.broker;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

public class MessageBroker {
  public enum Component { CONFIGURATION, WORKSPACE, PREVIEW, DASHBOARD, PLAYGROUND, DESIGN, ADHOC}
  public enum Module { MANAGE, MODEL, CONFIG, CHARTS, CHART, NONE}
  public enum Panel { REALTIME, HISTORY, INSIGHT, NONE}
  public enum Block { CONFIG, CHART, DETAIL, NONE}

  public enum Action {
    ADD_CHART,
    REMOVE_CHART,
    REMOVE_ALL_CHART,
    REMOVE_ALL_CHARTS_FOR_CONNECTION,
    REMOVE_ALL_CHARTS_FOR_TABLE_OR_VIEW,

    SET_CHECKBOX_COLUMN, SET_CHECKBOX_METRIC,
    EXPAND_COLLAPSE_ALL, CHART_LEGEND_STATE_ALL,
    SHOW_HIDE_CONFIG_ALL,
    CHANGE_TAB,
    COLOR_SCHEME_CHANGED,
    CHART_UI_SETTINGS_CHANGED,
    REALTIME_RANGE_CHANGE,
    HISTORY_RANGE_CHANGE,
    ADD_RAW_PANEL,
    REMOVE_RAW_PANEL,
    HISTORY_CUSTOM_UI_RANGE_CHANGE,
    ADD_CHART_FILTER, REMOVE_CHART_FILTER,
    SET_PROFILE_TASK_QUERY_KEY,
    START_PROFILE, STOP_PROFILE, PREVIEW_PROFILE,
    NEED_TO_SAVE_COMMENT,
    NEED_TO_SAVE_GROUP_FUNCTION,
    NEED_TO_UPDATE_LIST_DESIGN,
    SHOW_CHART_FULL,
    REMOVE_ADHOC_TAB,
    CLEAR_SELECTION_FOR_TABLE_OR_VIEW
  }

  private final Map<Destination, List<MessageAction>> receivers = new ConcurrentHashMap<>();

  private static volatile MessageBroker instance;


  private MessageBroker() {
    for (Component dest : Component.values()) {
      receivers.put(Destination.withDefault(dest), new ArrayList<>());
    }
  }

  public static MessageBroker getInstance() {
    if (instance == null) {
      synchronized (MessageBroker.class) {
        if (instance == null) {
          instance = new MessageBroker();
        }
      }
    }
    return instance;
  }

  public void addReceiver(Destination destination, MessageAction receiver) {
    receivers.computeIfAbsent(destination, k -> new CopyOnWriteArrayList<>()).add(receiver);
  }

  public void deleteReceiver(Destination destination, MessageAction receiver) {
    List<MessageAction> actions = receivers.get(destination);
    if (actions != null) {
      actions.remove(receiver);
      if (actions.isEmpty()) {
        receivers.remove(destination);
      }
    }
  }

  public void sendMessage(Message message) {
    List<MessageAction> messageActions = receivers.get(message.destination());
    if (messageActions != null) {
      messageActions.forEach(receiver -> receiver.receive(message));
    }
  }
}