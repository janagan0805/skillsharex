-- SkillShareX Migration v12: Additional structured Course Overview sections
-- Strictly additive. Preserves all existing courses, overviews, and Android compatibility.

ALTER TABLE courses
    ADD COLUMN ai_learning_objectives TEXT NULL AFTER ai_expected_outcomes,
    ADD COLUMN ai_practical_applications TEXT NULL AFTER ai_learning_objectives;
