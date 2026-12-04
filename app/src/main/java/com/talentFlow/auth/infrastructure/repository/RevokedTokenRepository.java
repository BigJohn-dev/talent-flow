package com.talentFlow.auth.infrastructure.repository;

import com.talentFlow.auth.domain.RevokedToken;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface RevokedTokenRepository extends MongoRepository<RevokedToken, String> {
}
