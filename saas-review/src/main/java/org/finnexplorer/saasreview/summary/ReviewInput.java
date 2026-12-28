package org.finnexplorer.saasreview.summary;

/** All the model is told about a review: no names, contacts or receipt data. */
public record ReviewInput(String id, int rating, String comment) {}
