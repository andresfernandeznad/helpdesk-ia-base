package dev.miacademia.helpdesk.assignment;

/** Someone who can take tickets. "capacity" is how many they can have at the same time. */
public record Technician(String id, int capacity) {}
