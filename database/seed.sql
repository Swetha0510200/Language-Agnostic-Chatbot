-- ==============================================================================
-- Language Agnostic Chatbot - Seed Data
-- Note: Default admin user is bootstrapped securely at backend startup with BCrypt
-- hashing using APP_ADMIN_EMAIL and APP_ADMIN_PASSWORD environment variables.
-- ==============================================================================

USE language_agnostic_chatbot;
SET NAMES utf8mb4;

INSERT IGNORE INTO roles (name, description) VALUES
  ('ROLE_USER', 'Standard user role with multilingual chat, voice, feedback, and history access'),
  ('ROLE_ADMIN', 'Administrator role with document management, user governance, and analytics access');

INSERT IGNORE INTO supported_languages (code, name, native_name, bcp47_tag, bhashini_code, speech_supported, tts_supported, active) VALUES
  ('en', 'English', 'English', 'en-IN', 'en', TRUE, TRUE, TRUE),
  ('ta', 'Tamil', 'தமிழ்', 'ta-IN', 'ta', TRUE, TRUE, TRUE),
  ('hi', 'Hindi', 'हिन्दी', 'hi-IN', 'hi', TRUE, TRUE, TRUE),
  ('te', 'Telugu', 'తెలుగు', 'te-IN', 'te', TRUE, TRUE, TRUE),
  ('ml', 'Malayalam', 'മലയാളം', 'ml-IN', 'ml', TRUE, TRUE, TRUE);

INSERT IGNORE INTO chatbot_settings (setting_key, setting_value, description) VALUES
  ('min_confidence_threshold', '0.22', 'Minimum semantic retrieval confidence score (0.0 - 1.0) required before presenting a verified answer'),
  ('max_context_messages', '6', 'Number of recent conversation messages used for context-aware follow-up resolution'),
  ('enable_contradiction_check', 'true', 'Scan retrieved chunks across documents for potentially conflicting dates or numeric claims'),
  ('default_simplify_mode', 'false', 'Automatically include plain-language simplified explanations alongside answers'),
  ('strict_grounding_only', 'true', 'Block unverified generative answers when no matching verified document chunk or FAQ is found'),
  ('enable_external_public_sources', 'true', 'Allow trusted public reference lookup (Wikipedia summary API) when local KB has no match'),
  ('initial_admin_bootstrapped', 'false', 'Tracks whether one-time initial administrator setup has completed');
