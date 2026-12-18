package com.pausa.api.config.domain.port.in;

import com.pausa.api.config.domain.model.ConfigHeader;

import java.util.List;

public interface ListConfigHeadersQuery {

    List<ConfigHeader> listVisibleHeaders();
}
