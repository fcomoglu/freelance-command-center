package com.freelancecommandcenter;

import com.freelancecommandcenter.ai.application.port.out.KeyVerifier;
import com.freelancecommandcenter.ai.domain.ApiKey;
import com.freelancecommandcenter.shared.error.DomainException;
import com.freelancecommandcenter.shared.error.ErrorKind;

/** Stands in for Anthropic's key check: refuses every key that contains {@code rejected}. */
public class FakeKeyVerifier implements KeyVerifier {

    @Override
    public void verify(ApiKey key) {
        if (key.value().contains("rejected")) {
            throw new DomainException(ErrorKind.INVALID, "ai.key_rejected", "Fake refusal");
        }
    }
}
