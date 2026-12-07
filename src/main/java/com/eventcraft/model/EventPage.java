package com.eventcraft.model;

import java.util.List;

public record EventPage(List<Event> events, int currentPage, int totalPages, long totalItems) {}
