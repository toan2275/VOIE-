package com.example.voie.service;

import java.util.Map;

public interface ReferenceDataService {

    Map<String, Object> getQuickSamples();

    Map<String, Object> getConversations();

    Map<String, Object> getBenchmarks();
}
