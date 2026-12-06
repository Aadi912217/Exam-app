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

    val ALL_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2)
}
