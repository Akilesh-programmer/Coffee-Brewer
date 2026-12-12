package com.charbot.lms.repository;

import com.charbot.lms.entity.AppSettings;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SettingsRepository extends JpaRepository<AppSettings,Long> {}
