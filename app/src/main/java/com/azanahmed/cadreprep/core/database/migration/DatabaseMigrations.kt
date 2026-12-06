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

    val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
}
