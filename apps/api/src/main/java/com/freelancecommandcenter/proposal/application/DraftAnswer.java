package com.freelancecommandcenter.proposal.application;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

/** The structure the model answers a draft request in. */
record DraftAnswer(
        @JsonPropertyDescription("The proposal text, ready to paste into the platform's proposal form")
        String text,

        @JsonPropertyDescription("The suggested bid") Bid bid,

        @JsonPropertyDescription("ISO 639-1 code of the language the text is written in")
        String language) {

    record Bid(
            @JsonPropertyDescription("fixed for a price for the whole job, hourly for a rate per hour")
            Type type,

            @JsonPropertyDescription("The amount, without the currency")
            double amount,

            @JsonPropertyDescription("ISO 4217 code, the currency of the job's budget, USD when it has none")
            String currency) {}

    enum Type {
        fixed,
        hourly
    }
}
