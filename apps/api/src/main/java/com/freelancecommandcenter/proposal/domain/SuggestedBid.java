package com.freelancecommandcenter.proposal.domain;

import com.freelancecommandcenter.shared.money.Money;
import java.util.Objects;

/** The price a draft suggests: a fixed price for the whole job or an hourly rate. */
public record SuggestedBid(Type type, Money amount) {

    public SuggestedBid {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(amount, "amount");
    }

    public enum Type {
        FIXED,
        HOURLY
    }
}
