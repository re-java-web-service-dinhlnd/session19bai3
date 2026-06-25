package com.session19_bai3.repository;

import com.session19_bai3.entity.RefreshToken;
import com.session19_bai3.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;

@Repository
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByToken(String token);

    Optional<RefreshToken> findByUser_IdAndDeviceId(Long userId, String deviceId);

    void deleteByUser(User user);

    void deleteByUser_Id(Long userId);

    void deleteByUser_IdAndDeviceId(Long userId, String deviceId);

    void deleteByExpiryDateBefore(Instant dateTime);
}
