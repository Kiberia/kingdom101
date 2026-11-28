package com.gridtactics.server.model;

/** One card. {@code units} is how many people playing it releases. */
public record Card(String color, String rank, int units) {
}
