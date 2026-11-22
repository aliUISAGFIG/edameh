INSERT INTO technologien (name)
VALUES
    ('Java'),
    ('Spring Boot'),
    ('PostgreSQL'),
    ('React'),
    ('TypeScript'),
    ('Docker'),
    ('Python'),
    ('Angular'),
    ('Vue'),
    ('Node.js'),
    ('Kotlin'),
    ('Flutter'),
    ('AWS'),
    ('Git'),
    ('Figma')
ON CONFLICT (name) DO NOTHING;