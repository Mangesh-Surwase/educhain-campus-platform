-- Appendix A Taxonomy Seed: 10 categories and canonical campus skills
INSERT INTO skill_categories (tenant_id, name, slug, parent_id, icon, sort_order) VALUES
    (1, 'Programming', 'programming', NULL, 'code', 1),
    (1, 'Web & App Dev', 'web-app-dev', NULL, 'globe', 2),
    (1, 'Data & AI', 'data-ai', NULL, 'cpu', 3),
    (1, 'Design', 'design', NULL, 'palette', 4),
    (1, 'Core Engineering', 'core-engineering', NULL, 'wrench', 5),
    (1, 'Languages', 'languages', NULL, 'message-circle', 6),
    (1, 'Career', 'career', NULL, 'briefcase', 7),
    (1, 'Soft skills', 'soft-skills', NULL, 'users', 8),
    (1, 'Academics', 'academics', NULL, 'book-open', 9),
    (1, 'Creative & Lifestyle', 'creative-lifestyle', NULL, 'music', 10);

INSERT INTO skills (tenant_id, category_id, name, slug, aliases, status) VALUES
    -- 1. Programming
    (1, 1, 'Java', 'java', '["Core Java","JDK 21"]', 'ACTIVE'),
    (1, 1, 'Python', 'python', '["Python 3","Py"]', 'ACTIVE'),
    (1, 1, 'C/C++', 'c-cpp', '["C","C++","STL"]', 'ACTIVE'),
    (1, 1, 'JavaScript', 'javascript', '["JS","ES6"]', 'ACTIVE'),
    (1, 1, 'TypeScript', 'typescript', '["TS"]', 'ACTIVE'),
    (1, 1, 'Spring Boot', 'spring-boot', '["Spring","Java Microservices"]', 'ACTIVE'),
    (1, 1, 'Data Structures & Algorithms', 'dsa', '["DSA","Algorithms","LeetCode"]', 'ACTIVE'),
    (1, 1, 'SQL', 'sql', '["MySQL","PostgreSQL","Relational DB"]', 'ACTIVE'),
    (1, 1, 'Git/GitHub', 'git-github', '["Git","Version Control"]', 'ACTIVE'),
    (1, 1, 'Competitive Programming', 'competitive-programming', '["CP","ICPC","Codeforces"]', 'ACTIVE'),

    -- 2. Web & App Dev
    (1, 2, 'React', 'react', '["React.js","Frontend"]', 'ACTIVE'),
    (1, 2, 'HTML/CSS', 'html-css', '["Tailwind","CSS3","Responsive Design"]', 'ACTIVE'),
    (1, 2, 'Node.js', 'nodejs', '["Express","Node"]', 'ACTIVE'),
    (1, 2, 'Flutter', 'flutter', '["Dart","Cross-platform Mobile"]', 'ACTIVE'),
    (1, 2, 'Android (Kotlin)', 'android-kotlin', '["Kotlin","Jetpack Compose"]', 'ACTIVE'),
    (1, 2, 'REST API design', 'rest-api-design', '["OpenAPI","HTTP APIs"]', 'ACTIVE'),

    -- 3. Data & AI
    (1, 3, 'Data Analysis (Pandas)', 'data-analysis-pandas', '["Pandas","NumPy","EDA"]', 'ACTIVE'),
    (1, 3, 'Machine Learning basics', 'machine-learning-basics', '["ML","Scikit-Learn"]', 'ACTIVE'),
    (1, 3, 'Power BI', 'power-bi', '["BI Dashboards","DAX"]', 'ACTIVE'),
    (1, 3, 'Excel advanced', 'excel-advanced', '["Pivot Tables","VBA"]', 'ACTIVE'),
    (1, 3, 'Prompt engineering', 'prompt-engineering', '["LLMs","AI Workflows"]', 'ACTIVE'),

    -- 4. Design
    (1, 4, 'Figma', 'figma', '["Wireframing","Prototyping"]', 'ACTIVE'),
    (1, 4, 'Canva', 'canva', '["Posters","Decks"]', 'ACTIVE'),
    (1, 4, 'UI/UX basics', 'ui-ux-basics', '["Product Design","Usability"]', 'ACTIVE'),
    (1, 4, 'Video editing', 'video-editing', '["Premiere Pro","DaVinci Resolve"]', 'ACTIVE'),
    (1, 4, 'Photography', 'photography', '["Composition","Lightroom"]', 'ACTIVE'),
    (1, 4, 'Logo design', 'logo-design', '["Branding","Illustrator"]', 'ACTIVE'),

    -- 5. Core Engineering
    (1, 5, 'Arduino', 'arduino', '["Microcontrollers","IoT"]', 'ACTIVE'),
    (1, 5, 'Embedded C', 'embedded-c', '["Firmware","ARM"]', 'ACTIVE'),
    (1, 5, 'AutoCAD', 'autocad', '["CAD","2D/3D Drafting"]', 'ACTIVE'),
    (1, 5, 'MATLAB', 'matlab', '["Simulink","Signal Processing"]', 'ACTIVE'),
    (1, 5, 'Circuit design', 'circuit-design', '["PCB","KiCad"]', 'ACTIVE'),

    -- 6. Languages
    (1, 6, 'English communication', 'english-communication', '["Spoken English","Fluency"]', 'ACTIVE'),
    (1, 6, 'German', 'german', '["Deutsch A1","A2"]', 'ACTIVE'),
    (1, 6, 'Japanese', 'japanese', '["JLPT N5"]', 'ACTIVE'),
    (1, 6, 'Marathi writing', 'marathi-writing', '["Marathi"]', 'ACTIVE'),
    (1, 6, 'Hindi', 'hindi', '["Hindi Communication"]', 'ACTIVE'),

    -- 7. Career
    (1, 7, 'Résumé review', 'resume-review', '["CV","ATS Resume"]', 'ACTIVE'),
    (1, 7, 'Mock interviews (technical/HR)', 'mock-interviews', '["Technical Interview","HR Prep"]', 'ACTIVE'),
    (1, 7, 'Group discussion', 'group-discussion', '["GD","Placement Prep"]', 'ACTIVE'),
    (1, 7, 'LinkedIn profile', 'linkedin-profile', '["Personal Branding"]', 'ACTIVE'),
    (1, 7, 'Internship search', 'internship-search', '["Job Hunt","Cold Emailing"]', 'ACTIVE'),

    -- 8. Soft skills
    (1, 8, 'Public speaking', 'public-speaking', '["Stage Confidence","Toastmasters"]', 'ACTIVE'),
    (1, 8, 'Presentation design', 'presentation-design', '["Pitch Decks","Slides"]', 'ACTIVE'),
    (1, 8, 'Time management', 'time-management', '["Productivity"]', 'ACTIVE'),
    (1, 8, 'Leadership', 'leadership', '["Team Management","Club Lead"]', 'ACTIVE'),

    -- 9. Academics
    (1, 9, 'Engineering Mathematics', 'engineering-mathematics', '["Calculus","Linear Algebra"]', 'ACTIVE'),
    (1, 9, 'Physics', 'physics', '["Engineering Physics"]', 'ACTIVE'),
    (1, 9, 'Digital Electronics', 'digital-electronics', '["Logic Gates","Verilog"]', 'ACTIVE'),
    (1, 9, 'DBMS', 'dbms', '["Normalization","Transactions"]', 'ACTIVE'),
    (1, 9, 'OS', 'operating-systems', '["Operating Systems","Concurrency"]', 'ACTIVE'),
    (1, 9, 'Computer Networks', 'computer-networks', '["TCP/IP","HTTP","DNS"]', 'ACTIVE'),

    -- 10. Creative & Lifestyle
    (1, 10, 'Guitar', 'guitar', '["Acoustic Guitar","Chords"]', 'ACTIVE'),
    (1, 10, 'Singing', 'singing', '["Vocals"]', 'ACTIVE'),
    (1, 10, 'Chess', 'chess', '["Openings","Endgame"]', 'ACTIVE'),
    (1, 10, 'Fitness basics', 'fitness-basics', '["Strength","Nutrition"]', 'ACTIVE'),
    (1, 10, 'Cooking', 'cooking', '["Quick Meals"]', 'ACTIVE');
