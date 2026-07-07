package com.lol.beapi.lolbeapi.state.auth.store;

import java.time.Instant;

public interface SignupTokenStore {

    void markAsUsed(String jti, Instant expiry);
}
