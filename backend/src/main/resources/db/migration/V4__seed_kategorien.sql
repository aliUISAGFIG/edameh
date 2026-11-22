-- دسته‌بندی‌های ثابت MVP را به جدول موجود اضافه می‌کنیم.
-- اگر نامی از قبل وجود داشته باشد، دوباره درج نمی‌شود.

INSERT INTO kategorien (name)
VALUES
    ('BACKEND'),
    ('FRONTEND'),
    ('FULL_STACK'),
    ('MOBILE'),
    ('DEVOPS'),
    ('UI_UX'),
    ('SONSTIGES')
ON CONFLICT (name) DO NOTHING;