package com.azanahmed.cadreprep.core.database.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object DatabaseMigrations {
    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `mock_blueprints` (
                    `blueprint_id` TEXT NOT NULL,
                    `exam_id` TEXT,
                    `authority_id` TEXT,
                    `title` TEXT NOT NULL,
                    `description` TEXT NOT NULL,
                    `blueprint_type` TEXT NOT NULL,
                    `verification_status` TEXT NOT NULL,
                    `publication_status` TEXT NOT NULL,
                    `duration_seconds` INTEGER NOT NULL,
                    `total_questions` INTEGER NOT NULL,
                    `default_positive_marks` TEXT NOT NULL,
                    `default_negative_marks` TEXT NOT NULL,
                    `unattempted_marks` TEXT NOT NULL,
                    `passing_percentage` TEXT,
                    `allow_pause_exit` INTEGER NOT NULL,
                    `allow_section_jumping` INTEGER NOT NULL,
                    `section_locked` INTEGER NOT NULL,
                    `shuffle_questions` INTEGER NOT NULL,
                    `instructions_text` TEXT NOT NULL,
                    `content_version` INTEGER NOT NULL,
                    `created_at_epoch_ms` INTEGER NOT NULL,
                    `updated_at_epoch_ms` INTEGER NOT NULL,
                    PRIMARY KEY(`blueprint_id`),
                    FOREIGN KEY(`exam_id`) REFERENCES `exams`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL,
                    FOREIGN KEY(`authority_id`) REFERENCES `examination_authorities`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_mock_blueprints_exam_id` ON `mock_blueprints` (`exam_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_mock_blueprints_authority_id` ON `mock_blueprints` (`authority_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_mock_blueprints_pub_type` ON `mock_blueprints` (`publication_status`, `blueprint_type`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `mock_blueprint_sources` (
                    `source_id` TEXT NOT NULL,
                    `blueprint_id` TEXT NOT NULL,
                    `source_title` TEXT NOT NULL,
                    `issuing_authority` TEXT NOT NULL,
                    `official_url` TEXT NOT NULL,
                    `document_section` TEXT,
                    `verification_date_epoch_ms` INTEGER NOT NULL,
                    `applicable_exam_note` TEXT NOT NULL,
                    PRIMARY KEY(`source_id`),
                    FOREIGN KEY(`blueprint_id`) REFERENCES `mock_blueprints`(`blueprint_id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_mock_blueprint_sources_blueprint_id` ON `mock_blueprint_sources` (`blueprint_id`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `mock_sections` (
                    `section_id` TEXT NOT NULL,
                    `blueprint_id` TEXT NOT NULL,
                    `order_index` INTEGER NOT NULL,
                    `title` TEXT NOT NULL,
                    `question_count` INTEGER NOT NULL,
                    `positive_marks` TEXT NOT NULL,
                    `negative_marks` TEXT NOT NULL,
                    `unattempted_marks` TEXT NOT NULL,
                    `section_duration_seconds` INTEGER,
                    `filter_subject_ids_csv` TEXT NOT NULL,
                    `filter_topic_id` TEXT,
                    `filter_difficulty` TEXT,
                    `filter_exam_id` TEXT,
                    PRIMARY KEY(`section_id`),
                    FOREIGN KEY(`blueprint_id`) REFERENCES `mock_blueprints`(`blueprint_id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `idx_mock_sections_blueprint_order` ON `mock_sections` (`blueprint_id`, `order_index`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `mock_exam_attempts` (
                    `attempt_id` TEXT NOT NULL,
                    `blueprint_id` TEXT,
                    `blueprint_type` TEXT NOT NULL,
                    `verification_status` TEXT NOT NULL,
                    `exam_id` TEXT,
                    `authority_id` TEXT,
                    `title_snapshot` TEXT NOT NULL,
                    `duration_seconds_snapshot` INTEGER NOT NULL,
                    `total_questions_snapshot` INTEGER NOT NULL,
                    `positive_marks_snapshot` TEXT NOT NULL,
                    `negative_marks_snapshot` TEXT NOT NULL,
                    `unattempted_marks_snapshot` TEXT NOT NULL,
                    `passing_percentage_snapshot` TEXT,
                    `allow_pause_exit_snapshot` INTEGER NOT NULL,
                    `section_locked_snapshot` INTEGER NOT NULL,
                    `authoritative_source_summary_snapshot` TEXT,
                    `status` TEXT NOT NULL,
                    `current_question_index` INTEGER NOT NULL,
                    `started_at_epoch_ms` INTEGER,
                    `started_elapsed_realtime_ms` INTEGER,
                    `started_boot_count` INTEGER,
                    `deadline_epoch_ms` INTEGER,
                    `last_known_remaining_ms` INTEGER NOT NULL,
                    `last_updated_elapsed_realtime_ms` INTEGER,
                    `last_updated_epoch_ms` INTEGER,
                    `submitted_at_epoch_ms` INTEGER,
                    `time_used_seconds` INTEGER NOT NULL,
                    `clock_anomaly_detected` INTEGER NOT NULL,
                    `clock_anomaly_reason` TEXT,
                    `is_development_simulation` INTEGER NOT NULL,
                    `raw_score` TEXT,
                    `max_score` TEXT,
                    `percentage_score` TEXT,
                    `correct_count` INTEGER NOT NULL,
                    `incorrect_count` INTEGER NOT NULL,
                    `unanswered_count` INTEGER NOT NULL,
                    `created_at_epoch_ms` INTEGER NOT NULL,
                    PRIMARY KEY(`attempt_id`)
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_mock_attempts_status_updated` ON `mock_exam_attempts` (`status`, `last_updated_epoch_ms`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_mock_attempts_submitted_at` ON `mock_exam_attempts` (`submitted_at_epoch_ms`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `mock_attempt_sections` (
                    `attempt_id` TEXT NOT NULL,
                    `section_id` TEXT NOT NULL,
                    `order_index` INTEGER NOT NULL,
                    `title` TEXT NOT NULL,
                    `question_count` INTEGER NOT NULL,
                    `positive_marks` TEXT NOT NULL,
                    `negative_marks` TEXT NOT NULL,
                    `unattempted_marks` TEXT NOT NULL,
                    PRIMARY KEY(`attempt_id`, `order_index`),
                    FOREIGN KEY(`attempt_id`) REFERENCES `mock_exam_attempts`(`attempt_id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent(),
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `mock_attempt_questions` (
                    `attempt_id` TEXT NOT NULL,
                    `order_index` INTEGER NOT NULL,
                    `section_index` INTEGER NOT NULL,
                    `section_title` TEXT NOT NULL,
                    `question_id` TEXT NOT NULL,
                    PRIMARY KEY(`attempt_id`, `order_index`),
                    FOREIGN KEY(`attempt_id`) REFERENCES `mock_exam_attempts`(`attempt_id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                    FOREIGN KEY(`question_id`) REFERENCES `questions`(`question_id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `idx_mock_attempt_questions_unique` ON `mock_attempt_questions` (`attempt_id`, `question_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_mock_attempt_questions_question_id` ON `mock_attempt_questions` (`question_id`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `mock_attempt_answers` (
                    `attempt_id` TEXT NOT NULL,
                    `question_id` TEXT NOT NULL,
                    `selected_option_id` TEXT,
                    `is_marked_for_review` INTEGER NOT NULL,
                    `visited` INTEGER NOT NULL,
                    `answering_duration_ms` INTEGER NOT NULL,
                    `updated_at_epoch_ms` INTEGER NOT NULL,
                    PRIMARY KEY(`attempt_id`, `question_id`),
                    FOREIGN KEY(`attempt_id`) REFERENCES `mock_exam_attempts`(`attempt_id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                    FOREIGN KEY(`question_id`) REFERENCES `questions`(`question_id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_mock_attempt_answers_question_id` ON `mock_attempt_answers` (`question_id`)")
        }
    }

    val MIGRATION_2_3: Migration = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `practice_sessions` ADD COLUMN `challenge_date_key` TEXT")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `question_attempt_events` (
                    `event_id` TEXT NOT NULL,
                    `source_type` TEXT NOT NULL,
                    `source_id` TEXT NOT NULL,
                    `question_id` TEXT NOT NULL,
                    `subject_id` TEXT NOT NULL,
                    `topic_id` TEXT NOT NULL,
                    `difficulty` TEXT NOT NULL,
                    `selected_option_id` TEXT NOT NULL,
                    `is_correct` INTEGER NOT NULL,
                    `answering_duration_ms` INTEGER NOT NULL,
                    `answered_at_epoch_ms` INTEGER NOT NULL,
                    `karachi_date_key` TEXT NOT NULL,
                    `is_mistake_revision` INTEGER NOT NULL,
                    `is_development_content` INTEGER NOT NULL,
                    `verification_status_snapshot` TEXT NOT NULL,
                    `publication_status_snapshot` TEXT NOT NULL,
                    PRIMARY KEY(`event_id`),
                    FOREIGN KEY(`question_id`) REFERENCES `questions`(`question_id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`subject_id`) REFERENCES `subjects`(`subject_id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`topic_id`) REFERENCES `topics`(`topic_id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `idx_qae_unique_source_question` ON `question_attempt_events` (`source_type`, `source_id`, `question_id`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `idx_qae_question_time` ON `question_attempt_events` (`question_id`, `answered_at_epoch_ms`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `idx_qae_subject_time` ON `question_attempt_events` (`subject_id`, `answered_at_epoch_ms`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `idx_qae_topic_time` ON `question_attempt_events` (`topic_id`, `answered_at_epoch_ms`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `idx_qae_date_key` ON `question_attempt_events` (`karachi_date_key`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `idx_qae_source_time` ON `question_attempt_events` (`source_type`, `answered_at_epoch_ms`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `idx_qae_dev_time` ON `question_attempt_events` (`is_development_content`, `answered_at_epoch_ms`)",
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `user_progress` (
                    `question_id` TEXT NOT NULL,
                    `subject_id` TEXT NOT NULL,
                    `topic_id` TEXT NOT NULL,
                    `total_attempts` INTEGER NOT NULL,
                    `correct_count` INTEGER NOT NULL,
                    `incorrect_count` INTEGER NOT NULL,
                    `last_attempted_at_epoch_ms` INTEGER NOT NULL,
                    `total_duration_ms` INTEGER NOT NULL,
                    `avg_duration_ms` INTEGER NOT NULL,
                    `needs_revision` INTEGER NOT NULL,
                    `consecutive_correct_revision` INTEGER NOT NULL,
                    `last_correct` INTEGER NOT NULL,
                    `last_incorrect_at_epoch_ms` INTEGER,
                    `mastered_at_epoch_ms` INTEGER,
                    `is_development_content` INTEGER NOT NULL,
                    PRIMARY KEY(`question_id`),
                    FOREIGN KEY(`question_id`) REFERENCES `questions`(`question_id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`subject_id`) REFERENCES `subjects`(`subject_id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`topic_id`) REFERENCES `topics`(`topic_id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `idx_up_revision_subject` ON `user_progress` (`needs_revision`, `subject_id`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `idx_up_topic` ON `user_progress` (`topic_id`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `idx_up_last_attempted` ON `user_progress` (`last_attempted_at_epoch_ms`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `idx_up_subject_revision` ON `user_progress` (`subject_id`, `needs_revision`)",
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `daily_challenges` (
                    `date_key` TEXT NOT NULL,
                    `challenge_id` TEXT NOT NULL,
                    `is_development_content` INTEGER NOT NULL,
                    `question_count` INTEGER NOT NULL,
                    `practice_session_id` TEXT,
                    `status` TEXT NOT NULL,
                    `correct_count` INTEGER NOT NULL,
                    `wrong_count` INTEGER NOT NULL,
                    `unanswered_count` INTEGER NOT NULL,
                    `duration_ms` INTEGER NOT NULL,
                    `created_at_epoch_ms` INTEGER NOT NULL,
                    `started_at_epoch_ms` INTEGER,
                    `completed_at_epoch_ms` INTEGER,
                    PRIMARY KEY(`date_key`),
                    FOREIGN KEY(`practice_session_id`) REFERENCES `practice_sessions`(`session_id`) ON UPDATE NO ACTION ON DELETE SET NULL
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `idx_dc_status_date` ON `daily_challenges` (`status`, `date_key`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `idx_dc_session_id` ON `daily_challenges` (`practice_session_id`)",
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `daily_challenge_questions` (
                    `date_key` TEXT NOT NULL,
                    `order_index` INTEGER NOT NULL,
                    `question_id` TEXT NOT NULL,
                    PRIMARY KEY(`date_key`, `order_index`),
                    FOREIGN KEY(`date_key`) REFERENCES `daily_challenges`(`date_key`) ON UPDATE NO ACTION ON DELETE CASCADE,
                    FOREIGN KEY(`question_id`) REFERENCES `questions`(`question_id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `idx_dcq_unique_question` ON `daily_challenge_questions` (`date_key`, `question_id`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `idx_dcq_question_id` ON `daily_challenge_questions` (`question_id`)",
            )
        }
    }

    val MIGRATION_3_4: Migration = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // 1. Create new Phase 5 tables
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `local_account_profiles` (
                    `owner_id` TEXT NOT NULL,
                    `firebase_uid` TEXT,
                    `display_name` TEXT,
                    `email` TEXT,
                    `photo_url` TEXT,
                    `is_guest` INTEGER NOT NULL,
                    `is_active` INTEGER NOT NULL,
                    `last_signed_in_epoch_ms` INTEGER,
                    `last_synced_epoch_ms` INTEGER,
                    `created_at_epoch_ms` INTEGER NOT NULL,
                    `updated_at_epoch_ms` INTEGER NOT NULL,
                    PRIMARY KEY(`owner_id`)
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_lap_active` ON `local_account_profiles` (`is_active`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_lap_firebase_uid` ON `local_account_profiles` (`firebase_uid`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `account_preferences` (
                    `owner_id` TEXT NOT NULL,
                    `onboarding_completed` INTEGER NOT NULL,
                    `selected_exam_ids_csv` TEXT NOT NULL,
                    `daily_question_target` INTEGER NOT NULL,
                    `wifi_only_downloads` INTEGER NOT NULL,
                    `cloud_sync_enabled` INTEGER NOT NULL,
                    `updated_at_epoch_ms` INTEGER NOT NULL,
                    `last_synced_updated_at_epoch_ms` INTEGER,
                    PRIMARY KEY(`owner_id`)
                )
                """.trimIndent(),
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `pending_sync_ops` (
                    `op_id` TEXT NOT NULL,
                    `owner_id` TEXT NOT NULL,
                    `entity_type` TEXT NOT NULL,
                    `entity_id` TEXT NOT NULL,
                    `operation_type` TEXT NOT NULL,
                    `payload_json` TEXT NOT NULL,
                    `idempotency_key` TEXT NOT NULL,
                    `status` TEXT NOT NULL,
                    `retry_count` INTEGER NOT NULL,
                    `last_error` TEXT,
                    `created_at_epoch_ms` INTEGER NOT NULL,
                    `updated_at_epoch_ms` INTEGER NOT NULL,
                    `next_retry_at_epoch_ms` INTEGER NOT NULL,
                    PRIMARY KEY(`op_id`)
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `idx_pso_owner_entity_unique` ON `pending_sync_ops` (`owner_id`, `entity_type`, `entity_id`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `idx_pso_owner_status_retry` ON `pending_sync_ops` (`owner_id`, `status`, `next_retry_at_epoch_ms`)",
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `sync_state` (
                    `owner_id` TEXT NOT NULL,
                    `last_successful_sync_epoch_ms` INTEGER,
                    `last_attempt_sync_epoch_ms` INTEGER,
                    `last_cursor_epoch_ms` INTEGER NOT NULL,
                    `last_error` TEXT,
                    `merge_status` TEXT NOT NULL,
                    `merge_source_guest_id` TEXT,
                    `updated_at_epoch_ms` INTEGER NOT NULL,
                    PRIMARY KEY(`owner_id`)
                )
                """.trimIndent(),
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `content_packs` (
                    `pack_id` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `description` TEXT NOT NULL,
                    `pack_type` TEXT NOT NULL,
                    `is_free` INTEGER NOT NULL,
                    `remote_latest_version` INTEGER NOT NULL,
                    `installed_version` INTEGER NOT NULL,
                    `download_url` TEXT NOT NULL,
                    `sha256` TEXT NOT NULL,
                    `size_bytes` INTEGER NOT NULL,
                    `question_count` INTEGER NOT NULL,
                    `blueprint_count` INTEGER NOT NULL,
                    `install_state` TEXT NOT NULL,
                    `progress_percent` INTEGER NOT NULL,
                    `local_file_path` TEXT,
                    `last_error` TEXT,
                    `installed_at_epoch_ms` INTEGER,
                    `updated_at_epoch_ms` INTEGER NOT NULL,
                    PRIMARY KEY(`pack_id`)
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_cp_install_state` ON `content_packs` (`install_state`, `updated_at_epoch_ms`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `question_snapshots` (
                    `question_id` TEXT NOT NULL,
                    `content_version` INTEGER NOT NULL,
                    `pack_id` TEXT NOT NULL,
                    `statement` TEXT NOT NULL,
                    `options_json` TEXT NOT NULL,
                    `correct_option_id` TEXT NOT NULL,
                    `explanation` TEXT NOT NULL,
                    `distractor_explanation` TEXT NOT NULL,
                    `subject_id` TEXT NOT NULL,
                    `topic_id` TEXT NOT NULL,
                    `difficulty` TEXT NOT NULL,
                    `source_reference` TEXT NOT NULL,
                    `source_title` TEXT NOT NULL,
                    `source_location` TEXT,
                    `verification_status` TEXT NOT NULL,
                    `publication_status` TEXT NOT NULL,
                    `captured_at_epoch_ms` INTEGER NOT NULL,
                    PRIMARY KEY(`question_id`, `content_version`)
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_qs_pack_id` ON `question_snapshots` (`pack_id`)")

            // Seed local guest profile & sync_state row
            db.execSQL(
                """
                INSERT OR IGNORE INTO `local_account_profiles` (
                    `owner_id`, `firebase_uid`, `display_name`, `email`, `photo_url`,
                    `is_guest`, `is_active`, `last_signed_in_epoch_ms`, `last_synced_epoch_ms`,
                    `created_at_epoch_ms`, `updated_at_epoch_ms`
                ) VALUES ('guest_local', NULL, 'Guest Candidate', NULL, NULL, 1, 1, NULL, NULL, 0, 0)
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT OR IGNORE INTO `sync_state` (
                    `owner_id`, `last_successful_sync_epoch_ms`, `last_attempt_sync_epoch_ms`,
                    `last_cursor_epoch_ms`, `last_error`, `merge_status`, `merge_source_guest_id`, `updated_at_epoch_ms`
                ) VALUES ('guest_local', NULL, NULL, 0, NULL, 'NONE', NULL, 0)
                """.trimIndent(),
            )

            // 2. Extend existing tables in place with owner_id / metadata columns
            db.execSQL("ALTER TABLE `practice_sessions` ADD COLUMN `owner_id` TEXT NOT NULL DEFAULT 'guest_local'")
            db.execSQL("ALTER TABLE `practice_sessions` ADD COLUMN `updated_at_epoch_ms` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("UPDATE `practice_sessions` SET `updated_at_epoch_ms` = `last_active_at_epoch_ms`")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_ps_owner_status_active` ON `practice_sessions` (`owner_id`, `status`, `last_active_at_epoch_ms`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_ps_owner_completed` ON `practice_sessions` (`owner_id`, `completed_at_epoch_ms`)")

            db.execSQL("ALTER TABLE `mock_exam_attempts` ADD COLUMN `owner_id` TEXT NOT NULL DEFAULT 'guest_local'")
            db.execSQL("ALTER TABLE `mock_exam_attempts` ADD COLUMN `updated_at_epoch_ms` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("UPDATE `mock_exam_attempts` SET `updated_at_epoch_ms` = COALESCE(`last_updated_epoch_ms`, `created_at_epoch_ms`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_mock_attempts_owner_status_updated` ON `mock_exam_attempts` (`owner_id`, `status`, `last_updated_epoch_ms`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_mock_attempts_owner_submitted` ON `mock_exam_attempts` (`owner_id`, `submitted_at_epoch_ms`)")

            db.execSQL("ALTER TABLE `question_reports` ADD COLUMN `owner_id` TEXT NOT NULL DEFAULT 'guest_local'")
            db.execSQL("ALTER TABLE `question_reports` ADD COLUMN `synced_at_epoch_ms` INTEGER")
            db.execSQL("ALTER TABLE `question_reports` ADD COLUMN `remote_doc_id` TEXT")
            db.execSQL("ALTER TABLE `question_reports` ADD COLUMN `updated_at_epoch_ms` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("UPDATE `question_reports` SET `updated_at_epoch_ms` = `created_at_epoch_ms`")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_qr_owner_question_created` ON `question_reports` (`owner_id`, `question_id`, `created_at_epoch_ms`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_qr_owner_status` ON `question_reports` (`owner_id`, `local_status`)")

            db.execSQL("ALTER TABLE `installed_content_metadata` ADD COLUMN `pack_type` TEXT NOT NULL DEFAULT 'QUESTIONS'")
            db.execSQL("ALTER TABLE `installed_content_metadata` ADD COLUMN `sha256` TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE `installed_content_metadata` ADD COLUMN `size_bytes` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `installed_content_metadata` ADD COLUMN `install_state` TEXT NOT NULL DEFAULT 'INSTALLED'")

            // 3. Rebuild bookmarks with composite PK (owner_id, question_id)
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `bookmarks_new` (
                    `owner_id` TEXT NOT NULL DEFAULT 'guest_local',
                    `question_id` TEXT NOT NULL,
                    `created_at_epoch_ms` INTEGER NOT NULL,
                    `is_deleted` INTEGER NOT NULL DEFAULT 0,
                    `updated_at_epoch_ms` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`owner_id`, `question_id`),
                    FOREIGN KEY(`question_id`) REFERENCES `questions`(`question_id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO `bookmarks_new` (`owner_id`, `question_id`, `created_at_epoch_ms`, `is_deleted`, `updated_at_epoch_ms`)
                SELECT 'guest_local', `question_id`, `created_at_epoch_ms`, 0, `created_at_epoch_ms` FROM `bookmarks`
                """.trimIndent(),
            )
            db.execSQL("DROP TABLE `bookmarks`")
            db.execSQL("ALTER TABLE `bookmarks_new` RENAME TO `bookmarks`")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_bookmarks_owner_active_created` ON `bookmarks` (`owner_id`, `is_deleted`, `created_at_epoch_ms`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_bookmarks_question_id` ON `bookmarks` (`question_id`)")

            // 4. Rebuild question_attempt_events with owner-scoped unique index
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `question_attempt_events_new` (
                    `event_id` TEXT NOT NULL,
                    `source_type` TEXT NOT NULL,
                    `source_id` TEXT NOT NULL,
                    `question_id` TEXT NOT NULL,
                    `subject_id` TEXT NOT NULL,
                    `topic_id` TEXT NOT NULL,
                    `difficulty` TEXT NOT NULL,
                    `selected_option_id` TEXT NOT NULL,
                    `is_correct` INTEGER NOT NULL,
                    `answering_duration_ms` INTEGER NOT NULL,
                    `answered_at_epoch_ms` INTEGER NOT NULL,
                    `karachi_date_key` TEXT NOT NULL,
                    `is_mistake_revision` INTEGER NOT NULL,
                    `is_development_content` INTEGER NOT NULL,
                    `verification_status_snapshot` TEXT NOT NULL,
                    `publication_status_snapshot` TEXT NOT NULL,
                    `owner_id` TEXT NOT NULL DEFAULT 'guest_local',
                    `content_version` INTEGER NOT NULL DEFAULT 1,
                    `updated_at_epoch_ms` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`event_id`),
                    FOREIGN KEY(`question_id`) REFERENCES `questions`(`question_id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`subject_id`) REFERENCES `subjects`(`subject_id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`topic_id`) REFERENCES `topics`(`topic_id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO `question_attempt_events_new` (
                    `event_id`, `source_type`, `source_id`, `question_id`, `subject_id`, `topic_id`,
                    `difficulty`, `selected_option_id`, `is_correct`, `answering_duration_ms`,
                    `answered_at_epoch_ms`, `karachi_date_key`, `is_mistake_revision`, `is_development_content`,
                    `verification_status_snapshot`, `publication_status_snapshot`, `owner_id`, `content_version`, `updated_at_epoch_ms`
                )
                SELECT
                    `event_id`, `source_type`, `source_id`, `question_id`, `subject_id`, `topic_id`,
                    `difficulty`, `selected_option_id`, `is_correct`, `answering_duration_ms`,
                    `answered_at_epoch_ms`, `karachi_date_key`, `is_mistake_revision`, `is_development_content`,
                    `verification_status_snapshot`, `publication_status_snapshot`, 'guest_local', 1, `answered_at_epoch_ms`
                FROM `question_attempt_events`
                """.trimIndent(),
            )
            db.execSQL("DROP TABLE `question_attempt_events`")
            db.execSQL("ALTER TABLE `question_attempt_events_new` RENAME TO `question_attempt_events`")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `idx_qae_unique_source_question` ON `question_attempt_events` (`owner_id`, `source_type`, `source_id`, `question_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_qae_question_time` ON `question_attempt_events` (`question_id`, `answered_at_epoch_ms`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_qae_subject_time` ON `question_attempt_events` (`subject_id`, `answered_at_epoch_ms`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_qae_topic_time` ON `question_attempt_events` (`topic_id`, `answered_at_epoch_ms`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_qae_date_key` ON `question_attempt_events` (`karachi_date_key`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_qae_source_time` ON `question_attempt_events` (`source_type`, `answered_at_epoch_ms`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_qae_dev_time` ON `question_attempt_events` (`is_development_content`, `answered_at_epoch_ms`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_qae_owner_date_key` ON `question_attempt_events` (`owner_id`, `karachi_date_key`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_qae_owner_time` ON `question_attempt_events` (`owner_id`, `answered_at_epoch_ms`)")

            // 5. Rebuild user_progress with composite PK (owner_id, question_id)
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `user_progress_new` (
                    `owner_id` TEXT NOT NULL DEFAULT 'guest_local',
                    `question_id` TEXT NOT NULL,
                    `subject_id` TEXT NOT NULL,
                    `topic_id` TEXT NOT NULL,
                    `total_attempts` INTEGER NOT NULL,
                    `correct_count` INTEGER NOT NULL,
                    `incorrect_count` INTEGER NOT NULL,
                    `last_attempted_at_epoch_ms` INTEGER NOT NULL,
                    `total_duration_ms` INTEGER NOT NULL,
                    `avg_duration_ms` INTEGER NOT NULL,
                    `needs_revision` INTEGER NOT NULL,
                    `consecutive_correct_revision` INTEGER NOT NULL,
                    `last_correct` INTEGER NOT NULL,
                    `last_incorrect_at_epoch_ms` INTEGER,
                    `mastered_at_epoch_ms` INTEGER,
                    `is_development_content` INTEGER NOT NULL,
                    PRIMARY KEY(`owner_id`, `question_id`),
                    FOREIGN KEY(`question_id`) REFERENCES `questions`(`question_id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`subject_id`) REFERENCES `subjects`(`subject_id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                    FOREIGN KEY(`topic_id`) REFERENCES `topics`(`topic_id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO `user_progress_new` (
                    `owner_id`, `question_id`, `subject_id`, `topic_id`, `total_attempts`,
                    `correct_count`, `incorrect_count`, `last_attempted_at_epoch_ms`, `total_duration_ms`,
                    `avg_duration_ms`, `needs_revision`, `consecutive_correct_revision`, `last_correct`,
                    `last_incorrect_at_epoch_ms`, `mastered_at_epoch_ms`, `is_development_content`
                )
                SELECT
                    'guest_local', `question_id`, `subject_id`, `topic_id`, `total_attempts`,
                    `correct_count`, `incorrect_count`, `last_attempted_at_epoch_ms`, `total_duration_ms`,
                    `avg_duration_ms`, `needs_revision`, `consecutive_correct_revision`, `last_correct`,
                    `last_incorrect_at_epoch_ms`, `mastered_at_epoch_ms`, `is_development_content`
                FROM `user_progress`
                """.trimIndent(),
            )
            db.execSQL("DROP TABLE `user_progress`")
            db.execSQL("ALTER TABLE `user_progress_new` RENAME TO `user_progress`")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_up_owner_revision_subject` ON `user_progress` (`owner_id`, `needs_revision`, `subject_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_up_owner_topic` ON `user_progress` (`owner_id`, `topic_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_up_owner_last_attempted` ON `user_progress` (`owner_id`, `last_attempted_at_epoch_ms`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_up_owner_subject_revision` ON `user_progress` (`owner_id`, `subject_id`, `needs_revision`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_up_question_id` ON `user_progress` (`question_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_up_subject_id` ON `user_progress` (`subject_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_up_topic_id` ON `user_progress` (`topic_id`)")

            // 6. Rebuild daily_challenges & daily_challenge_questions with composite PKs (via temporary staging)
            db.execSQL(
                """
                CREATE TEMP TABLE `tmp_daily_challenge_questions` AS
                SELECT 'guest_local' AS `owner_id`, `date_key`, `order_index`, `question_id`
                FROM `daily_challenge_questions`
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TEMP TABLE `tmp_daily_challenges` AS
                SELECT
                    'guest_local' AS `owner_id`, `date_key`, `challenge_id`, `is_development_content`,
                    `question_count`, `practice_session_id`, `status`, `correct_count`, `wrong_count`,
                    `unanswered_count`, `duration_ms`, `created_at_epoch_ms`, `started_at_epoch_ms`,
                    `completed_at_epoch_ms`,
                    COALESCE(`completed_at_epoch_ms`, `started_at_epoch_ms`, `created_at_epoch_ms`) AS `updated_at_epoch_ms`
                FROM `daily_challenges`
                """.trimIndent(),
            )
            db.execSQL("DROP TABLE `daily_challenge_questions`")
            db.execSQL("DROP TABLE `daily_challenges`")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `daily_challenges` (
                    `owner_id` TEXT NOT NULL DEFAULT 'guest_local',
                    `date_key` TEXT NOT NULL,
                    `challenge_id` TEXT NOT NULL,
                    `is_development_content` INTEGER NOT NULL,
                    `question_count` INTEGER NOT NULL,
                    `practice_session_id` TEXT,
                    `status` TEXT NOT NULL,
                    `correct_count` INTEGER NOT NULL,
                    `wrong_count` INTEGER NOT NULL,
                    `unanswered_count` INTEGER NOT NULL,
                    `duration_ms` INTEGER NOT NULL,
                    `created_at_epoch_ms` INTEGER NOT NULL,
                    `started_at_epoch_ms` INTEGER,
                    `completed_at_epoch_ms` INTEGER,
                    `updated_at_epoch_ms` INTEGER NOT NULL DEFAULT 0,
                    PRIMARY KEY(`owner_id`, `date_key`),
                    FOREIGN KEY(`practice_session_id`) REFERENCES `practice_sessions`(`session_id`) ON UPDATE NO ACTION ON DELETE SET NULL
                )
                """.trimIndent(),
            )
            db.execSQL("INSERT INTO `daily_challenges` SELECT * FROM `tmp_daily_challenges`")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_dc_owner_status_date` ON `daily_challenges` (`owner_id`, `status`, `date_key`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_dc_session_id` ON `daily_challenges` (`practice_session_id`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `daily_challenge_questions` (
                    `owner_id` TEXT NOT NULL DEFAULT 'guest_local',
                    `date_key` TEXT NOT NULL,
                    `order_index` INTEGER NOT NULL,
                    `question_id` TEXT NOT NULL,
                    PRIMARY KEY(`owner_id`, `date_key`, `order_index`),
                    FOREIGN KEY(`owner_id`, `date_key`) REFERENCES `daily_challenges`(`owner_id`, `date_key`) ON UPDATE NO ACTION ON DELETE CASCADE,
                    FOREIGN KEY(`question_id`) REFERENCES `questions`(`question_id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                )
                """.trimIndent(),
            )
            db.execSQL("INSERT INTO `daily_challenge_questions` SELECT * FROM `tmp_daily_challenge_questions`")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `idx_dcq_unique_question` ON `daily_challenge_questions` (`owner_id`, `date_key`, `question_id`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `idx_dcq_question_id` ON `daily_challenge_questions` (`question_id`)")

            db.execSQL("DROP TABLE `tmp_daily_challenge_questions`")
            db.execSQL("DROP TABLE `tmp_daily_challenges`")
        }
    }

    val MIGRATION_4_5: Migration = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `ai_saved_learning_artifacts` (
                    `artifact_id` TEXT NOT NULL,
                    `owner_id` TEXT NOT NULL,
                    `artifact_type` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `subject_id` TEXT,
                    `topic_id` TEXT,
                    `content_json` TEXT NOT NULL,
                    `summary_text` TEXT NOT NULL,
                    `model_id` TEXT NOT NULL,
                    `prompt_version` TEXT NOT NULL,
                    `created_at_epoch_ms` INTEGER NOT NULL,
                    `updated_at_epoch_ms` INTEGER NOT NULL,
                    PRIMARY KEY(`artifact_id`)
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `idx_asla_owner_type_updated` ON `ai_saved_learning_artifacts` (`owner_id`, `artifact_type`, `updated_at_epoch_ms`)",
            )
        }
    }

    val MIGRATION_5_6: Migration = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `user_entitlements_cache` (
                    `owner_id` TEXT NOT NULL,
                    `entitlement_id` TEXT NOT NULL,
                    `product_id` TEXT NOT NULL,
                    `tier` TEXT NOT NULL,
                    `status` TEXT NOT NULL,
                    `verification_source` TEXT NOT NULL,
                    `expires_at_epoch_ms` INTEGER,
                    `grace_until_epoch_ms` INTEGER,
                    `last_verified_at_epoch_ms` INTEGER NOT NULL,
                    `is_verified_server_record` INTEGER NOT NULL,
                    `updated_at_epoch_ms` INTEGER NOT NULL,
                    PRIMARY KEY(`owner_id`, `entitlement_id`)
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `idx_uec_owner_status` ON `user_entitlements_cache` (`owner_id`, `status`)",
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `idx_uec_owner_expires` ON `user_entitlements_cache` (`owner_id`, `expires_at_epoch_ms`)",
            )
        }
    }

    val MIGRATION_6_7: Migration = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `ai_output_reports` (
                    `report_id` TEXT NOT NULL,
                    `owner_id` TEXT NOT NULL,
                    `feature_surface` TEXT NOT NULL,
                    `reason` TEXT NOT NULL,
                    `sanitized_note` TEXT NOT NULL,
                    `subject_id` TEXT,
                    `topic_id` TEXT,
                    `question_id` TEXT,
                    `model_id` TEXT NOT NULL,
                    `prompt_version` TEXT NOT NULL,
                    `report_status` TEXT NOT NULL,
                    `created_at_epoch_ms` INTEGER NOT NULL,
                    `updated_at_epoch_ms` INTEGER NOT NULL,
                    PRIMARY KEY(`report_id`)
                )
                """.trimIndent(),
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `idx_aor_owner_created` ON `ai_output_reports` (`owner_id`, `created_at_epoch_ms`)",
            )
        }
    }

    val ALL_MIGRATIONS: Array<Migration> = arrayOf(
        MIGRATION_1_2,
        MIGRATION_2_3,
        MIGRATION_3_4,
        MIGRATION_4_5,
        MIGRATION_5_6,
        MIGRATION_6_7,
    )
}
