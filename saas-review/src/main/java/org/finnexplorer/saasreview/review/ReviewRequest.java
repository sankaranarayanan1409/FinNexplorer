package org.finnexplorer.saasreview.review;

import java.util.UUID;

record ReviewRequest(UUID receiptId, int rating, String comment) {}
