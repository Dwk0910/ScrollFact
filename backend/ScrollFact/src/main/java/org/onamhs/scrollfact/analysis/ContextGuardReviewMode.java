package org.onamhs.scrollfact.analysis;

/** Server-selected review path. Does not change the public report contract or reset a budget. */
enum ContextGuardReviewMode {
    SOURCE_REVIEW, CONNECTION_GRAPH;
    static ContextGuardReviewMode configured(String value) {
        if(value==null||value.isBlank()||value.equals("source_review"))return SOURCE_REVIEW;
        if(value.equals("connection_graph"))return CONNECTION_GRAPH;
        throw new IllegalArgumentException("SCROLLFACT_CONTEXT_REVIEW_MODE must be source_review or connection_graph");
    }
    static ContextGuardReviewMode environment() {
        return configured(System.getenv("SCROLLFACT_CONTEXT_REVIEW_MODE"));
    }
    ContextGuardReviewer configure(ContextGuardReviewer reviewer) {
        return this==CONNECTION_GRAPH?reviewer.withConnectionGraphReview():reviewer;
    }
}
