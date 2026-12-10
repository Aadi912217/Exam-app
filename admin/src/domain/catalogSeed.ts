import type {
  EditorialAuthority,
  EditorialExam,
  EditorialSubject,
  EditorialTopic,
} from './types';

export const SEED_AUTHORITIES: Omit<EditorialAuthority, 'updatedByUid' | 'updatedAtEpochMs'>[] = [
  {
    authorityId: 'fpsc',
    shortName: 'FPSC',
    fullName: 'Federal Public Service Commission',
    category: 'FEDERAL',
    classificationLabel: 'Federal Recruitment Authority',
    isOfficialCommission: true,
    summary:
      'Constitutional federal body conducting general recruitment and competitive screening for federal ministries, divisions, and departments across Pakistan.',
    verificationNotice:
      'Examination pattern information will be added after official-source verification.',
    displayOrder: 1,
    officialSources: [
      {
        label: 'FPSC Official Portal',
        url: 'https://www.fpsc.gov.pk',
        description: 'Official advertisements, general recruitment notices, and syllabus circulars.',
      },
    ],
  },
  {
    authorityId: 'ppsc',
    shortName: 'PPSC',
    fullName: 'Punjab Public Service Commission',
    category: 'PUNJAB',
    classificationLabel: 'Provincial Public Service Commission',
    isOfficialCommission: true,
    summary:
      'Provincial recruitment authority managing screening tests and merit selections for civil and departmental posts in the Government of Punjab.',
    verificationNotice:
      'Examination pattern information will be added after official-source verification.',
    displayOrder: 2,
    officialSources: [
      {
        label: 'PPSC Official Portal',
        url: 'https://www.ppsc.gop.pk',
        description: 'Official Punjab recruitment advertisements, schedules, and candidate instructions.',
      },
    ],
  },
  {
    authorityId: 'nts',
    shortName: 'NTS',
    fullName: 'National Testing Service',
    category: 'TESTING_AGENCIES',
    classificationLabel: 'National Testing Agency',
    isOfficialCommission: false,
    summary:
      'National testing organization administering standardized recruitment, screening, and aptitude tests for public-sector and partner institutions.',
    verificationNotice:
      'Examination pattern information will be added after official-source verification.',
    displayOrder: 3,
    officialSources: [
      {
        label: 'NTS Official Portal',
        url: 'https://www.nts.org.pk',
        description: 'Official test announcements, candidate portals, and test-specific outlines.',
      },
    ],
  },
  {
    authorityId: 'etea',
    shortName: 'ETEA',
    fullName: 'Educational Testing and Evaluation Agency',
    category: 'TESTING_AGENCIES',
    classificationLabel: 'Testing & Evaluation Agency (KP)',
    isOfficialCommission: false,
    summary:
      'Testing and evaluation agency conducting recruitment screening and aptitude assessments across Khyber Pakhtunkhwa public departments.',
    verificationNotice:
      'Examination pattern information will be added after official-source verification.',
    displayOrder: 4,
    officialSources: [
      {
        label: 'ETEA Official Portal',
        url: 'https://etea.edu.pk',
        description: 'Official ETEA recruitment projects, roll-number notices, and instructions.',
      },
    ],
  },
  {
    authorityId: 'kppsc',
    shortName: 'KPPSC',
    fullName: 'Khyber Pakhtunkhwa Public Service Commission',
    category: 'KHYBER_PAKHTUNKHWA',
    classificationLabel: 'Provincial Public Service Commission',
    isOfficialCommission: true,
    summary:
      'Provincial public service commission responsible for competitive and general recruitment for Khyber Pakhtunkhwa government cadres.',
    verificationNotice:
      'Examination pattern information will be added after official-source verification.',
    displayOrder: 5,
    officialSources: [
      {
        label: 'KPPSC Official Portal',
        url: 'https://www.kppsc.gov.pk',
        description: 'Official KPPSC advertisements, syllabus notices, and selection updates.',
      },
    ],
  },
  {
    authorityId: 'gb_recruitment',
    shortName: 'GB Recruitment',
    fullName: 'Gilgit-Baltistan Recruitment',
    category: 'GILGIT_BALTISTAN',
    classificationLabel: 'Regional Recruitment Category',
    isOfficialCommission: false,
    summary:
      'Regional preparation category covering Gilgit-Baltistan departmental recruitment, federal seats allocated to Gilgit-Baltistan, and regional testing agency drives. This is a preparation category rather than a single public service commission.',
    verificationNotice:
      'Examination pattern information will be added after official-source verification.',
    displayOrder: 6,
    officialSources: [
      {
        label: 'Government of Gilgit-Baltistan',
        url: 'https://gilgitbaltistan.gov.pk',
        description: 'Official regional government announcements and departmental portals.',
      },
      {
        label: 'Gilgit-Baltistan Testing Service (GBTS)',
        url: 'https://gbts.pmrugb.gov.pk',
        description: 'Official GB regional testing announcements and candidate notices.',
      },
    ],
  },
];

export const SEED_EXAMS: Omit<EditorialExam, 'updatedByUid' | 'updatedAtEpochMs'>[] = [
  {
    examId: 'fpsc_general_recruitment',
    authorityId: 'fpsc',
    title: 'FPSC General Recruitment Preparation',
    categoryTag: 'Federal General Cadre',
    description:
      'Structured preparation track covering foundational federal screening subjects and general ability domains.',
    patternVerificationStatus: 'UNVERIFIED_PENDING_OFFICIAL_SOURCE',
    officialSourceUrl: 'https://www.fpsc.gov.pk',
  },
  {
    examId: 'ppsc_general_recruitment',
    authorityId: 'ppsc',
    title: 'PPSC General Recruitment Preparation',
    categoryTag: 'Provincial General Cadre',
    description:
      'Core general ability and multidisciplinary preparation category for Punjab recruitment pathways.',
    patternVerificationStatus: 'UNVERIFIED_PENDING_OFFICIAL_SOURCE',
    officialSourceUrl: 'https://www.ppsc.gop.pk',
  },
  {
    examId: 'nts_aptitude_recruitment',
    authorityId: 'nts',
    title: 'NTS Recruitment & Aptitude Preparation',
    categoryTag: 'Standardized Testing',
    description:
      'Balanced aptitude and general recruitment preparation aligned with standardized testing subject areas.',
    patternVerificationStatus: 'UNVERIFIED_PENDING_OFFICIAL_SOURCE',
    officialSourceUrl: 'https://www.nts.org.pk',
  },
  {
    examId: 'etea_screening_recruitment',
    authorityId: 'etea',
    title: 'ETEA Recruitment & Screening Preparation',
    categoryTag: 'KP Testing & Screening',
    description:
      'Preparation track tailored for ETEA general screening and foundational subject mastery.',
    patternVerificationStatus: 'UNVERIFIED_PENDING_OFFICIAL_SOURCE',
    officialSourceUrl: 'https://etea.edu.pk',
  },
  {
    examId: 'kppsc_general_recruitment',
    authorityId: 'kppsc',
    title: 'KPPSC General Ability Preparation',
    categoryTag: 'Provincial General Cadre',
    description:
      'Preparation category for KP provincial screening and general recruitment examinations.',
    patternVerificationStatus: 'UNVERIFIED_PENDING_OFFICIAL_SOURCE',
    officialSourceUrl: 'https://www.kppsc.gov.pk',
  },
  {
    examId: 'gb_regional_recruitment',
    authorityId: 'gb_recruitment',
    title: 'Gilgit-Baltistan Regional Recruitment Prep',
    categoryTag: 'Regional Recruitment Category',
    description:
      'Dedicated preparation category for Gilgit-Baltistan candidates preparing for regional testing drives and federal quota posts.',
    patternVerificationStatus: 'UNVERIFIED_PENDING_OFFICIAL_SOURCE',
    officialSourceUrl: 'https://gbts.pmrugb.gov.pk',
  },
];

export const SEED_SUBJECTS: EditorialSubject[] = [
  { subjectId: 'pak_studies', name: 'Pakistan Studies', description: 'Freedom movement, constitutional evolution, geography, rivers, economy, and state governance.', displayOrder: 1, supportsTemporalExpiry: false, active: true },
  { subjectId: 'eng_grammar', name: 'English Grammar', description: 'Parts of speech, tenses, voice, narration, prepositions, and sentence correction.', displayOrder: 2, supportsTemporalExpiry: false, active: true },
  { subjectId: 'eng_vocab', name: 'English Vocabulary', description: 'Synonyms, antonyms, idioms, one-word substitution, and verbal analogies.', displayOrder: 3, supportsTemporalExpiry: false, active: true },
  { subjectId: 'gen_knowledge', name: 'General Knowledge', description: 'World geography, international organizations, capitals, currencies, history, and global institutions.', displayOrder: 4, supportsTemporalExpiry: false, active: true },
  { subjectId: 'islamic_studies', name: 'Islamic Studies', description: 'Quranic knowledge, Seerah, pillars of Islam, Islamic history, and foundational jurisprudence.', displayOrder: 5, supportsTemporalExpiry: false, active: true },
  { subjectId: 'basic_math', name: 'Basic Mathematics', description: 'Percentages, ratios, averages, profit and loss, algebra, geometry, and speed-distance-time.', displayOrder: 6, supportsTemporalExpiry: false, active: true },
  { subjectId: 'comp_knowledge', name: 'Computer Knowledge', description: 'Computer fundamentals, hardware, software, operating systems, MS Office, networking, and cybersecurity.', displayOrder: 7, supportsTemporalExpiry: false, active: true },
  { subjectId: 'everyday_science', name: 'Everyday Science', description: 'Human biology, physics, chemistry, solar system, environment, and scientific units.', displayOrder: 8, supportsTemporalExpiry: false, active: true },
  { subjectId: 'analytical_reasoning', name: 'Analytical Reasoning', description: 'Number/letter series, coding-decoding, syllogisms, blood relations, direction sense, and logic puzzles.', displayOrder: 9, supportsTemporalExpiry: false, active: true },
  { subjectId: 'current_affairs', name: 'Current Affairs', description: 'Dated Pakistan developments, diplomacy, economy, global events, science, and sports.', displayOrder: 10, supportsTemporalExpiry: true, active: true },
];

export const SEED_TOPICS: EditorialTopic[] = [
  { topicId: 'pak_freedom_movement', subjectId: 'pak_studies', name: 'Freedom Movement', description: 'Constitutional and political milestones from 1857 to 1947.', displayOrder: 1, active: true },
  { topicId: 'pak_constitutional_history', subjectId: 'pak_studies', name: 'Constitutional History', description: 'Objectives Resolution and the 1956, 1962, and 1973 Constitutions.', displayOrder: 2, active: true },
  { topicId: 'pak_geography', subjectId: 'pak_studies', name: 'Geography', description: 'Mountain ranges, passes, plateaus, borders, and provinces.', displayOrder: 3, active: true },
  { topicId: 'pak_rivers_resources', subjectId: 'pak_studies', name: 'Rivers and Resources', description: 'Indus Basin rivers, barrages, dams, and mineral resources.', displayOrder: 4, active: true },
  { topicId: 'pak_economy', subjectId: 'pak_studies', name: 'Economy', description: 'Agriculture, industry, trade, and national economic indicators.', displayOrder: 5, active: true },
  { topicId: 'pak_governance', subjectId: 'pak_studies', name: 'Governance', description: 'Parliamentary structure, federal institutions, and civic framework.', displayOrder: 6, active: true },
  { topicId: 'eng_parts_of_speech', subjectId: 'eng_grammar', name: 'Parts of Speech', description: 'Nouns, pronouns, verbs, adjectives, adverbs, conjunctions, and articles.', displayOrder: 1, active: true },
  { topicId: 'eng_tenses', subjectId: 'eng_grammar', name: 'Tenses', description: 'Present, past, future, and conditional verb forms.', displayOrder: 2, active: true },
  { topicId: 'eng_voice', subjectId: 'eng_grammar', name: 'Active and Passive Voice', description: 'Voice transformations across tenses and sentence types.', displayOrder: 3, active: true },
  { topicId: 'eng_narration', subjectId: 'eng_grammar', name: 'Direct and Indirect Speech', description: 'Reported speech tense, pronoun, and adverbial shifts.', displayOrder: 4, active: true },
  { topicId: 'eng_prepositions', subjectId: 'eng_grammar', name: 'Prepositions', description: 'Time, place, direction, and fixed prepositional phrases.', displayOrder: 5, active: true },
  { topicId: 'eng_sentence_correction', subjectId: 'eng_grammar', name: 'Sentence Correction', description: 'Subject-verb agreement, parallelism, and modifiers.', displayOrder: 6, active: true },
  { topicId: 'vocab_synonyms', subjectId: 'eng_vocab', name: 'Synonyms', description: 'Words with equivalent or closely related meanings.', displayOrder: 1, active: true },
  { topicId: 'vocab_antonyms', subjectId: 'eng_vocab', name: 'Antonyms', description: 'Words expressing opposite meanings in context.', displayOrder: 2, active: true },
  { topicId: 'vocab_idioms', subjectId: 'eng_vocab', name: 'Idioms', description: 'Common English idioms and phrasal expressions.', displayOrder: 3, active: true },
  { topicId: 'vocab_one_word', subjectId: 'eng_vocab', name: 'One-Word Substitution', description: 'Concise single-word equivalents for descriptive phrases.', displayOrder: 4, active: true },
  { topicId: 'vocab_analogies', subjectId: 'eng_vocab', name: 'Analogies', description: 'Word-pair semantic relationships.', displayOrder: 5, active: true },
  { topicId: 'gk_world_geography', subjectId: 'gen_knowledge', name: 'World Geography', description: 'Continents, oceans, straits, deserts, and mountain systems.', displayOrder: 1, active: true },
  { topicId: 'gk_intl_orgs', subjectId: 'gen_knowledge', name: 'International Organisations', description: 'UN agencies, regional blocs, and treaty organizations.', displayOrder: 2, active: true },
  { topicId: 'gk_capitals_currencies', subjectId: 'gen_knowledge', name: 'Capitals and Currencies', description: 'National capitals and official currencies worldwide.', displayOrder: 3, active: true },
  { topicId: 'gk_history', subjectId: 'gen_knowledge', name: 'History', description: 'Key milestones in world and regional history.', displayOrder: 4, active: true },
  { topicId: 'gk_important_institutions', subjectId: 'gen_knowledge', name: 'Important Institutions', description: 'Global financial, judicial, and scientific institutions.', displayOrder: 5, active: true },
  { topicId: 'isl_quranic_knowledge', subjectId: 'islamic_studies', name: 'Quranic Knowledge', description: 'Surahs, revelation periods, and foundational Quranic facts.', displayOrder: 1, active: true },
  { topicId: 'isl_seerah', subjectId: 'islamic_studies', name: 'Seerah', description: 'Life of Prophet Muhammad (PBUH) in Makkah and Madinah.', displayOrder: 2, active: true },
  { topicId: 'isl_pillars', subjectId: 'islamic_studies', name: 'Pillars of Islam', description: 'Shahadah, Salah, Zakah, Sawm, and Hajj.', displayOrder: 3, active: true },
  { topicId: 'isl_history', subjectId: 'islamic_studies', name: 'Islamic History', description: 'Khulafa-e-Rashideen and major early historical events.', displayOrder: 4, active: true },
  { topicId: 'isl_concepts', subjectId: 'islamic_studies', name: 'Basic Islamic Concepts', description: 'Hadith, Fiqh, Sunnah, and ethical principles.', displayOrder: 5, active: true },
  { topicId: 'math_percentages', subjectId: 'basic_math', name: 'Percentages', description: 'Percentage change, base comparisons, and fraction conversions.', displayOrder: 1, active: true },
  { topicId: 'math_ratios', subjectId: 'basic_math', name: 'Ratios', description: 'Ratios, proportions, and proportional sharing.', displayOrder: 2, active: true },
  { topicId: 'math_averages', subjectId: 'basic_math', name: 'Averages', description: 'Arithmetic mean, weighted averages, and missing terms.', displayOrder: 3, active: true },
  { topicId: 'math_profit_loss', subjectId: 'basic_math', name: 'Profit and Loss', description: 'Cost price, selling price, discount, and margin percentage.', displayOrder: 4, active: true },
  { topicId: 'math_algebra', subjectId: 'basic_math', name: 'Algebra', description: 'Linear equations, algebraic identities, and word problems.', displayOrder: 5, active: true },
  { topicId: 'math_geometry', subjectId: 'basic_math', name: 'Geometry', description: 'Triangles, circles, perimeter, area, and angles.', displayOrder: 6, active: true },
  { topicId: 'math_speed_distance', subjectId: 'basic_math', name: 'Speed, Distance and Time', description: 'Relative speed, average speed, and unit conversions.', displayOrder: 7, active: true },
  { topicId: 'comp_fundamentals', subjectId: 'comp_knowledge', name: 'Computer Fundamentals', description: 'Generations, binary data units, and processing cycle.', displayOrder: 1, active: true },
  { topicId: 'comp_hardware', subjectId: 'comp_knowledge', name: 'Hardware', description: 'CPU, RAM, ROM, storage media, and input/output devices.', displayOrder: 2, active: true },
  { topicId: 'comp_software', subjectId: 'comp_knowledge', name: 'Software', description: 'System software, utilities, and application software.', displayOrder: 3, active: true },
  { topicId: 'comp_os', subjectId: 'comp_knowledge', name: 'Operating Systems', description: 'Process scheduling, memory management, and file systems.', displayOrder: 4, active: true },
  { topicId: 'comp_ms_office', subjectId: 'comp_knowledge', name: 'Microsoft Office', description: 'Word, Excel formulas, PowerPoint, and keyboard shortcuts.', displayOrder: 5, active: true },
  { topicId: 'comp_networking', subjectId: 'comp_knowledge', name: 'Networking', description: 'OSI layers, protocols, IP addressing, and network devices.', displayOrder: 6, active: true },
  { topicId: 'comp_internet_security', subjectId: 'comp_knowledge', name: 'Internet and Cybersecurity', description: 'Web protocols, encryption, malware, and safe practices.', displayOrder: 7, active: true },
  { topicId: 'sci_human_biology', subjectId: 'everyday_science', name: 'Human Biology', description: 'Organs, blood circulation, vitamins, and diseases.', displayOrder: 1, active: true },
  { topicId: 'sci_physics', subjectId: 'everyday_science', name: 'Physics', description: 'Laws of motion, optics, electricity, and energy.', displayOrder: 2, active: true },
  { topicId: 'sci_chemistry', subjectId: 'everyday_science', name: 'Chemistry', description: 'Elements, acids/bases, gases, and everyday compounds.', displayOrder: 3, active: true },
  { topicId: 'sci_solar_system', subjectId: 'everyday_science', name: 'Solar System', description: 'Planets, satellites, eclipses, and astronomy basics.', displayOrder: 4, active: true },
  { topicId: 'sci_environment', subjectId: 'everyday_science', name: 'Environment', description: 'Atmosphere layers, greenhouse gases, and ecology.', displayOrder: 5, active: true },
  { topicId: 'sci_units', subjectId: 'everyday_science', name: 'Units and Measurements', description: 'SI base/derived units and measuring instruments.', displayOrder: 6, active: true },
  { topicId: 'ar_number_series', subjectId: 'analytical_reasoning', name: 'Number Series', description: 'Arithmetic, geometric, and alternating sequence patterns.', displayOrder: 1, active: true },
  { topicId: 'ar_letter_series', subjectId: 'analytical_reasoning', name: 'Letter Series', description: 'Alphabetic progression and positional shifts.', displayOrder: 2, active: true },
  { topicId: 'ar_coding_decoding', subjectId: 'analytical_reasoning', name: 'Coding and Decoding', description: 'Cipher rules and symbol substitutions.', displayOrder: 3, active: true },
  { topicId: 'ar_syllogisms', subjectId: 'analytical_reasoning', name: 'Syllogisms', description: 'Categorical statements and valid deductive conclusions.', displayOrder: 4, active: true },
  { topicId: 'ar_blood_relations', subjectId: 'analytical_reasoning', name: 'Blood Relations', description: 'Family tree and multi-generational relationship deductions.', displayOrder: 5, active: true },
  { topicId: 'ar_direction_sense', subjectId: 'analytical_reasoning', name: 'Direction Sense', description: 'Turns, bearings, and net displacement.', displayOrder: 6, active: true },
  { topicId: 'ar_logical_puzzles', subjectId: 'analytical_reasoning', name: 'Logical Puzzles', description: 'Seating, ranking, and constraint scheduling problems.', displayOrder: 7, active: true },
  { topicId: 'ca_pakistan_dev', subjectId: 'current_affairs', name: 'Pakistan Developments', description: 'Dated constitutional, national, and administrative events.', displayOrder: 1, active: true },
  { topicId: 'ca_intl_relations', subjectId: 'current_affairs', name: 'International Relations', description: 'Dated diplomatic summits, treaties, and bilateral events.', displayOrder: 2, active: true },
  { topicId: 'ca_economy', subjectId: 'current_affairs', name: 'Economy', description: 'Dated fiscal, monetary, and multilateral economic agreements.', displayOrder: 3, active: true },
  { topicId: 'ca_global_events', subjectId: 'current_affairs', name: 'Major Global Events', description: 'Dated international conferences and global milestones.', displayOrder: 4, active: true },
  { topicId: 'ca_sci_tech', subjectId: 'current_affairs', name: 'Science and Technology', description: 'Dated space, computing, and research milestones.', displayOrder: 5, active: true },
  { topicId: 'ca_sports', subjectId: 'current_affairs', name: 'Sports', description: 'Dated international tournaments and championship records.', displayOrder: 6, active: true },
];
