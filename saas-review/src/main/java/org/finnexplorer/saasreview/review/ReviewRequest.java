package org.finnexplorer.saasreview.review;

import java.util.Map;
import java.util.UUID;

/** {@code attributes} is optional: attribute name to rating from 1 to 5. */
record ReviewRequest(UUID receiptId, int rating, String comment, Map<String, Integer> attributes) {}
