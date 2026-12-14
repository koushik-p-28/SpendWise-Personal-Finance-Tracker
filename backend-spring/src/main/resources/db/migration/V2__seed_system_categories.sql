-- ============================================================
--  V2 — Seed the 10 system categories (user_id = NULL)
--
--  These are shared by all users and cannot be edited or deleted.
--  Colors are the final "soft gray" palette from the original app.
--  Do NOT run this logic on user register — it is a one-time seed.
-- ============================================================

INSERT INTO categories (user_id, name, icon, color) VALUES
    (NULL, 'Food & Dining',     '🍔', '#525252'),
    (NULL, 'Transportation',    '🚗', '#5e5e5e'),
    (NULL, 'Shopping',          '🛍️', '#6b6b6b'),
    (NULL, 'Entertainment',     '🎬', '#787878'),
    (NULL, 'Bills & Utilities', '💡', '#858585'),
    (NULL, 'Health',            '🏥', '#929292'),
    (NULL, 'Education',         '📚', '#9e9e9e'),
    (NULL, 'Salary',            '💰', '#ababab'),
    (NULL, 'Freelance',         '💻', '#b8b8b8'),
    (NULL, 'Other',             '📦', '#c4c4c4');
