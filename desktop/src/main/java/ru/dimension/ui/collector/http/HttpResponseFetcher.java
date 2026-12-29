package ru.dimension.ui.collector.http;

import java.io.IOException;
import ru.dimension.ui.collector.collect.common.HttpProtocol;

public interface HttpResponseFetcher {

  String fetchResponse(HttpProtocol httpProtocol) throws IOException;
}

