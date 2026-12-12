-- Search-first bird catalog: common orders, families and representative species.
CREATE TABLE IF NOT EXISTS bird_order (
  id              INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  code            VARCHAR(64)  NOT NULL,
  name            VARCHAR(64)  NOT NULL,
  scientific_name VARCHAR(128) NOT NULL,
  sort_order      INT          NOT NULL DEFAULT 0,
  UNIQUE KEY uk_bird_order_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS bird_family (
  id              INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  order_id        INT UNSIGNED NOT NULL,
  code            VARCHAR(64)  NOT NULL,
  name            VARCHAR(64)  NOT NULL,
  scientific_name VARCHAR(128) NOT NULL,
  sort_order      INT          NOT NULL DEFAULT 0,
  UNIQUE KEY uk_bird_family_code (code),
  KEY idx_bird_family_order (order_id),
  CONSTRAINT fk_bird_family_order FOREIGN KEY (order_id)
    REFERENCES bird_order(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS bird_habitat (
  id         INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  code       VARCHAR(32) NOT NULL,
  name       VARCHAR(32) NOT NULL,
  sort_order INT         NOT NULL DEFAULT 0,
  UNIQUE KEY uk_bird_habitat_code (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS bird_species (
  id                INT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  family_id         INT UNSIGNED NOT NULL,
  slug              VARCHAR(96)  NOT NULL,
  common_name       VARCHAR(64)  NOT NULL,
  scientific_name   VARCHAR(128) NOT NULL,
  english_name      VARCHAR(128) DEFAULT '',
  genus_name        VARCHAR(64)  DEFAULT '',
  aliases           VARCHAR(255) DEFAULT '',
  pinyin            VARCHAR(128) DEFAULT '',
  pinyin_initials   VARCHAR(32)  DEFAULT '',
  description       TEXT,
  image_url         VARCHAR(255) DEFAULT '',
  common_level      VARCHAR(16)  NOT NULL DEFAULT '未标注',
  residency         VARCHAR(16)  NOT NULL DEFAULT '未标注',
  protection_level  VARCHAR(32)  NOT NULL DEFAULT '三有名录',
  representative    TINYINT(1)   NOT NULL DEFAULT 0,
  enabled           TINYINT(1)   NOT NULL DEFAULT 1,
  search_text       TEXT,
  created_at        TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
  updated_at        TIMESTAMP    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_bird_species_slug (slug),
  UNIQUE KEY uk_bird_species_scientific (scientific_name),
  KEY idx_bird_species_family (family_id),
  KEY idx_bird_species_common_name (common_name),
  CONSTRAINT fk_bird_species_family FOREIGN KEY (family_id)
    REFERENCES bird_family(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS bird_species_habitat (
  species_id INT UNSIGNED NOT NULL,
  habitat_id INT UNSIGNED NOT NULL,
  PRIMARY KEY (species_id, habitat_id),
  KEY idx_bird_species_habitat_habitat (habitat_id),
  CONSTRAINT fk_bird_species_habitat_species FOREIGN KEY (species_id)
    REFERENCES bird_species(id) ON DELETE CASCADE,
  CONSTRAINT fk_bird_species_habitat_habitat FOREIGN KEY (habitat_id)
    REFERENCES bird_habitat(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS birding_sessions (
  id         BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  user_id    INT UNSIGNED NOT NULL,
  started_at DATE         NOT NULL,
  location   VARCHAR(128) NOT NULL DEFAULT '',
  weather    VARCHAR(64)  NOT NULL DEFAULT '',
  notes      VARCHAR(500) NOT NULL DEFAULT '',
  created_at TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
  updated_at TIMESTAMP    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_birding_sessions_user_time (user_id, started_at),
  CONSTRAINT fk_birding_sessions_user FOREIGN KEY (user_id)
    REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS bird_observations (
  id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  user_id     INT UNSIGNED NOT NULL,
  species_id  INT UNSIGNED NOT NULL,
  session_id  BIGINT UNSIGNED NULL,
  observed_at DATE         NOT NULL,
  location    VARCHAR(128) NOT NULL DEFAULT '',
  quantity    INT UNSIGNED NOT NULL DEFAULT 1,
  note        VARCHAR(500) NOT NULL DEFAULT '',
  photo_url   VARCHAR(255) NOT NULL DEFAULT '',
  created_at  TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
  updated_at  TIMESTAMP    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_bird_observations_user_time (user_id, observed_at),
  KEY idx_bird_observations_species (species_id),
  KEY idx_bird_observations_session (session_id),
  CONSTRAINT fk_bird_observations_user FOREIGN KEY (user_id)
    REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_bird_observations_species FOREIGN KEY (species_id)
    REFERENCES bird_species(id) ON DELETE CASCADE,
  CONSTRAINT fk_bird_observations_session FOREIGN KEY (session_id)
    REFERENCES birding_sessions(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS ai_identification_request (
  request_id              VARCHAR(64) NOT NULL PRIMARY KEY,
  user_id                 INT UNSIGNED NOT NULL,
  status                  VARCHAR(16) NOT NULL,
  predicted_scientific    VARCHAR(128) NOT NULL DEFAULT '',
  predicted_name          VARCHAR(128) NOT NULL DEFAULT '',
  model_version           VARCHAR(64) NOT NULL DEFAULT '',
  threshold               DECIMAL(8,6) NOT NULL DEFAULT 0,
  latency_ms              INT NOT NULL DEFAULT 0,
  created_at              TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  KEY idx_ai_identification_user_time (user_id, created_at),
  CONSTRAINT fk_ai_identification_user FOREIGN KEY (user_id)
    REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS ai_identification_feedback (
  request_id              VARCHAR(64) NOT NULL PRIMARY KEY,
  user_id                 INT UNSIGNED NOT NULL,
  result                  VARCHAR(32) NOT NULL,
  selected_scientific     VARCHAR(128) NOT NULL DEFAULT '',
  selected_species_id     INT UNSIGNED NULL,
  created_at              TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_ai_feedback_request FOREIGN KEY (request_id)
    REFERENCES ai_identification_request(request_id) ON DELETE CASCADE,
  CONSTRAINT fk_ai_feedback_user FOREIGN KEY (user_id)
    REFERENCES users(id) ON DELETE CASCADE,
  CONSTRAINT fk_ai_feedback_species FOREIGN KEY (selected_species_id)
    REFERENCES bird_species(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO bird_order (code, name, scientific_name, sort_order) VALUES
  ('PASSERIFORMES', '雀形目', 'Passeriformes', 10),
  ('ANSERIFORMES', '雁形目', 'Anseriformes', 20),
  ('PELECANIFORMES', '鹈形目', 'Pelecaniformes', 30),
  ('CHARADRIIFORMES', '鸻形目', 'Charadriiformes', 40),
  ('ACCIPITRIFORMES', '鹰形目', 'Accipitriformes', 50),
  ('FALCONIFORMES', '隼形目', 'Falconiformes', 60),
  ('STRIGIFORMES', '鸮形目', 'Strigiformes', 70),
  ('COLUMBIFORMES', '鸽形目', 'Columbiformes', 80),
  ('GALLIFORMES', '鸡形目', 'Galliformes', 90),
  ('GRUIFORMES', '鹤形目', 'Gruiformes', 100),
  ('CORACIIFORMES', '佛法僧目', 'Coraciiformes', 110),
  ('PICIFORMES', '啄木鸟目', 'Piciformes', 120),
  ('APODIFORMES', '雨燕目', 'Apodiformes', 130),
  ('CUCULIFORMES', '鹃形目', 'Cuculiformes', 140),
  ('PODICIPEDIFORMES', '䴙䴘目', 'Podicipediformes', 150),
  ('CICONIIFORMES', '鹳形目', 'Ciconiiformes', 160)
ON DUPLICATE KEY UPDATE
  name = VALUES(name),
  scientific_name = VALUES(scientific_name),
  sort_order = VALUES(sort_order);

INSERT INTO bird_family (order_id, code, name, scientific_name, sort_order) VALUES
  ((SELECT id FROM bird_order WHERE code='PASSERIFORMES'), 'CORVIDAE', '鸦科', 'Corvidae', 10),
  ((SELECT id FROM bird_order WHERE code='PASSERIFORMES'), 'PARIDAE', '山雀科', 'Paridae', 20),
  ((SELECT id FROM bird_order WHERE code='PASSERIFORMES'), 'HIRUNDINIDAE', '燕科', 'Hirundinidae', 30),
  ((SELECT id FROM bird_order WHERE code='PASSERIFORMES'), 'PASSERIDAE', '麻雀科', 'Passeridae', 40),
  ((SELECT id FROM bird_order WHERE code='PASSERIFORMES'), 'MUSCICAPIDAE', '鹟科', 'Muscicapidae', 50),
  ((SELECT id FROM bird_order WHERE code='PASSERIFORMES'), 'TURDIDAE', '鸫科', 'Turdidae', 60),
  ((SELECT id FROM bird_order WHERE code='PASSERIFORMES'), 'MOTACILLIDAE', '鹡鸰科', 'Motacillidae', 70),
  ((SELECT id FROM bird_order WHERE code='PASSERIFORMES'), 'LANIIDAE', '伯劳科', 'Laniidae', 80),
  ((SELECT id FROM bird_order WHERE code='PASSERIFORMES'), 'STURNIDAE', '椋鸟科', 'Sturnidae', 90),
  ((SELECT id FROM bird_order WHERE code='PASSERIFORMES'), 'LEIOTHRICHIDAE', '噪鹛科', 'Leiothrichidae', 100),
  ((SELECT id FROM bird_order WHERE code='PASSERIFORMES'), 'AEGITHALIDAE', '长尾山雀科', 'Aegithalidae', 110),
  ((SELECT id FROM bird_order WHERE code='PASSERIFORMES'), 'PHYLLOSCOPIDAE', '柳莺科', 'Phylloscopidae', 120),
  ((SELECT id FROM bird_order WHERE code='PASSERIFORMES'), 'FRINGILLIDAE', '燕雀科', 'Fringillidae', 130),
  ((SELECT id FROM bird_order WHERE code='PASSERIFORMES'), 'EMBERIZIDAE', '鹀科', 'Emberizidae', 140),
  ((SELECT id FROM bird_order WHERE code='PASSERIFORMES'), 'PYCNONOTIDAE', '鹎科', 'Pycnonotidae', 150),
  ((SELECT id FROM bird_order WHERE code='ANSERIFORMES'), 'ANATIDAE', '鸭科', 'Anatidae', 10),
  ((SELECT id FROM bird_order WHERE code='PELECANIFORMES'), 'ARDEIDAE', '鹭科', 'Ardeidae', 10),
  ((SELECT id FROM bird_order WHERE code='PELECANIFORMES'), 'THRESKIORNITHIDAE', '鹮科', 'Threskiornithidae', 20),
  ((SELECT id FROM bird_order WHERE code='CHARADRIIFORMES'), 'LARIDAE', '鸥科', 'Laridae', 10),
  ((SELECT id FROM bird_order WHERE code='CHARADRIIFORMES'), 'CHARADRIIDAE', '鸻科', 'Charadriidae', 20),
  ((SELECT id FROM bird_order WHERE code='CHARADRIIFORMES'), 'SCOLOPACIDAE', '鹬科', 'Scolopacidae', 30),
  ((SELECT id FROM bird_order WHERE code='ACCIPITRIFORMES'), 'ACCIPITRIDAE', '鹰科', 'Accipitridae', 10),
  ((SELECT id FROM bird_order WHERE code='FALCONIFORMES'), 'FALCONIDAE', '隼科', 'Falconidae', 10),
  ((SELECT id FROM bird_order WHERE code='STRIGIFORMES'), 'STRIGIDAE', '鸱鸮科', 'Strigidae', 10),
  ((SELECT id FROM bird_order WHERE code='COLUMBIFORMES'), 'COLUMBIDAE', '鸠鸽科', 'Columbidae', 10),
  ((SELECT id FROM bird_order WHERE code='GALLIFORMES'), 'PHASIANIDAE', '雉科', 'Phasianidae', 10),
  ((SELECT id FROM bird_order WHERE code='GRUIFORMES'), 'RALLIDAE', '秧鸡科', 'Rallidae', 10),
  ((SELECT id FROM bird_order WHERE code='GRUIFORMES'), 'GRUIDAE', '鹤科', 'Gruidae', 20),
  ((SELECT id FROM bird_order WHERE code='CORACIIFORMES'), 'ALCEDINIDAE', '翠鸟科', 'Alcedinidae', 10),
  ((SELECT id FROM bird_order WHERE code='PICIFORMES'), 'PICIDAE', '啄木鸟科', 'Picidae', 10),
  ((SELECT id FROM bird_order WHERE code='APODIFORMES'), 'APODIDAE', '雨燕科', 'Apodidae', 10),
  ((SELECT id FROM bird_order WHERE code='CUCULIFORMES'), 'CUCULIDAE', '杜鹃科', 'Cuculidae', 10),
  ((SELECT id FROM bird_order WHERE code='PODICIPEDIFORMES'), 'PODICIPEDIDAE', '䴙䴘科', 'Podicipedidae', 10),
  ((SELECT id FROM bird_order WHERE code='CICONIIFORMES'), 'CICONIIDAE', '鹳科', 'Ciconiidae', 10)
ON DUPLICATE KEY UPDATE
  order_id = VALUES(order_id),
  name = VALUES(name),
  scientific_name = VALUES(scientific_name),
  sort_order = VALUES(sort_order);

INSERT INTO bird_habitat (code, name, sort_order) VALUES
  ('WETLAND', '湿地', 10),
  ('WATER', '水域', 20),
  ('FOREST', '森林', 30),
  ('CITY', '城市', 40),
  ('FARMLAND', '农田', 50),
  ('GRASSLAND', '草原', 60),
  ('MOUNTAIN', '山地', 70),
  ('COAST', '海岸', 80)
ON DUPLICATE KEY UPDATE
  name = VALUES(name),
  sort_order = VALUES(sort_order);

INSERT INTO bird_species
  (family_id, slug, common_name, scientific_name, common_level, residency,
   protection_level, representative, image_url)
VALUES
  ((SELECT id FROM bird_family WHERE code='CORVIDAE'), 'magpie', '喜鹊', 'Pica serica', '常见', '留鸟', '三有名录', 1, '/image/0031.jpeg'),
  ((SELECT id FROM bird_family WHERE code='CORVIDAE'), 'azure-winged-magpie', '灰喜鹊', 'Cyanopica cyanus', '常见', '留鸟', '三有名录', 1, ''),
  ((SELECT id FROM bird_family WHERE code='CORVIDAE'), 'large-billed-crow', '大嘴乌鸦', 'Corvus macrorhynchos', '较常见', '留鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='PARIDAE'), 'great-tit', '大山雀', 'Parus minor', '常见', '留鸟', '三有名录', 1, '/image/屏幕截图%202026-07-01%20105711.png'),
  ((SELECT id FROM bird_family WHERE code='PARIDAE'), 'marsh-tit', '沼泽山雀', 'Poecile palustris', '较常见', '留鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='PARIDAE'), 'yellow-bellied-tit', '黄腹山雀', 'Pardaliparus venustulus', '较常见', '留鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='HIRUNDINIDAE'), 'barn-swallow', '家燕', 'Hirundo rustica', '常见', '夏候鸟', '三有名录', 1, ''),
  ((SELECT id FROM bird_family WHERE code='HIRUNDINIDAE'), 'red-rumped-swallow', '金腰燕', 'Cecropis daurica', '常见', '夏候鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='PASSERIDAE'), 'tree-sparrow', '树麻雀', 'Passer montanus', '常见', '留鸟', '三有名录', 1, '/image/0041.png'),
  ((SELECT id FROM bird_family WHERE code='PASSERIDAE'), 'russet-sparrow', '山麻雀', 'Passer cinnamomeus', '较常见', '留鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='MUSCICAPIDAE'), 'red-tailed-water-redstart', '红尾水鸲', 'Phoenicurus fuliginosus', '常见', '留鸟', '三有名录', 1, '/image/rj_shuiqu.jpg'),
  ((SELECT id FROM bird_family WHERE code='MUSCICAPIDAE'), 'daurian-redstart', '北红尾鸲', 'Phoenicurus auroreus', '常见', '冬候鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='MUSCICAPIDAE'), 'himalayan-redstart', '红胁蓝尾鸲', 'Tarsiger cyanurus', '较常见', '旅鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='TURDIDAE'), 'chinese-blackbird', '乌鸫', 'Turdus mandarinus', '常见', '留鸟', '三有名录', 1, ''),
  ((SELECT id FROM bird_family WHERE code='TURDIDAE'), 'grey-backed-thrush', '灰背鸫', 'Turdus hortulorum', '较常见', '冬候鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='TURDIDAE'), 'naumanns-thrush', '红尾斑鸫', 'Turdus naumanni', '较常见', '冬候鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='MOTACILLIDAE'), 'white-wagtail', '白鹡鸰', 'Motacilla alba', '常见', '留鸟', '三有名录', 1, ''),
  ((SELECT id FROM bird_family WHERE code='MOTACILLIDAE'), 'eastern-yellow-wagtail', '黄鹡鸰', 'Motacilla tschutschensis', '较常见', '旅鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='LANIIDAE'), 'long-tailed-shrike', '棕背伯劳', 'Lanius schach', '常见', '留鸟', '三有名录', 1, '/image/rj_bolao.jpg'),
  ((SELECT id FROM bird_family WHERE code='LANIIDAE'), 'brown-shrike', '红尾伯劳', 'Lanius cristatus', '较常见', '旅鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='STURNIDAE'), 'crested-myna', '八哥', 'Acridotheres cristatellus', '常见', '留鸟', '三有名录', 1, ''),
  ((SELECT id FROM bird_family WHERE code='STURNIDAE'), 'red-billed-starling', '丝光椋鸟', 'Spodiopsar sericeus', '较常见', '留鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='LEIOTHRICHIDAE'), 'chinese-hwamei', '画眉', 'Garrulax canorus', '较常见', '留鸟', '国家二级', 1, ''),
  ((SELECT id FROM bird_family WHERE code='LEIOTHRICHIDAE'), 'white-browed-laughingthrush', '白颊噪鹛', 'Pterorhinus sannio', '较常见', '留鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='AEGITHALIDAE'), 'silver-throated-bushtit', '银喉长尾山雀', 'Aegithalos glaucogularis', '常见', '留鸟', '三有名录', 1, ''),
  ((SELECT id FROM bird_family WHERE code='PHYLLOSCOPIDAE'), 'yellow-browed-warbler', '黄腰柳莺', 'Phylloscopus proregulus', '常见', '旅鸟', '三有名录', 1, '/image/rj_liuying.jpg'),
  ((SELECT id FROM bird_family WHERE code='PHYLLOSCOPIDAE'), 'dusky-warbler', '褐柳莺', 'Phylloscopus fuscatus', '较常见', '旅鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='FRINGILLIDAE'), 'oriental-greenfinch', '金翅雀', 'Chloris sinica', '常见', '留鸟', '三有名录', 1, ''),
  ((SELECT id FROM bird_family WHERE code='FRINGILLIDAE'), 'brambling', '燕雀', 'Fringilla montifringilla', '较常见', '冬候鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='EMBERIZIDAE'), 'black-faced-bunting', '灰头鹀', 'Emberiza spodocephala', '较常见', '旅鸟', '三有名录', 1, ''),
  ((SELECT id FROM bird_family WHERE code='EMBERIZIDAE'), 'tristrams-bunting', '白眉鹀', 'Emberiza tristrami', '较常见', '旅鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='PYCNONOTIDAE'), 'light-vented-bulbul', '白头鹎', 'Pycnonotus sinensis', '常见', '留鸟', '三有名录', 1, '/image/rj_baitoubei.jpg'),
  ((SELECT id FROM bird_family WHERE code='PYCNONOTIDAE'), 'red-whiskered-bulbul', '红耳鹎', 'Pycnonotus jocosus', '较常见', '留鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='ANATIDAE'), 'mallard', '绿头鸭', 'Anas platyrhynchos', '常见', '冬候鸟', '三有名录', 1, '/image/0052.png'),
  ((SELECT id FROM bird_family WHERE code='ANATIDAE'), 'eastern-spot-billed-duck', '斑嘴鸭', 'Anas zonorhyncha', '常见', '留鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='ANATIDAE'), 'mandarin-duck', '鸳鸯', 'Aix galericulata', '较常见', '留鸟', '国家二级', 1, ''),
  ((SELECT id FROM bird_family WHERE code='ANATIDAE'), 'swan-goose', '鸿雁', 'Anser cygnoides', '较常见', '冬候鸟', '国家二级', 0, ''),
  ((SELECT id FROM bird_family WHERE code='ANATIDAE'), 'ruddy-shelduck', '赤麻鸭', 'Tadorna ferruginea', '常见', '冬候鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='ARDEIDAE'), 'night-heron', '夜鹭', 'Nycticorax nycticorax', '常见', '留鸟', '三有名录', 1, '/image/ye1.gif'),
  ((SELECT id FROM bird_family WHERE code='ARDEIDAE'), 'grey-heron', '苍鹭', 'Ardea cinerea', '常见', '留鸟', '三有名录', 1, ''),
  ((SELECT id FROM bird_family WHERE code='ARDEIDAE'), 'little-egret', '白鹭', 'Egretta garzetta', '常见', '留鸟', '三有名录', 1, ''),
  ((SELECT id FROM bird_family WHERE code='ARDEIDAE'), 'chinese-pond-heron', '池鹭', 'Ardeola bacchus', '常见', '夏候鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='ARDEIDAE'), 'cattle-egret', '牛背鹭', 'Bubulcus ibis', '较常见', '夏候鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='THRESKIORNITHIDAE'), 'crested-ibis', '朱鹮', 'Nipponia nippon', '少见', '留鸟', '国家一级', 1, ''),
  ((SELECT id FROM bird_family WHERE code='THRESKIORNITHIDAE'), 'eurasian-spoonbill', '白琵鹭', 'Platalea leucorodia', '较常见', '冬候鸟', '国家二级', 0, ''),
  ((SELECT id FROM bird_family WHERE code='LARIDAE'), 'black-headed-gull', '红嘴鸥', 'Chroicocephalus ridibundus', '常见', '冬候鸟', '三有名录', 1, '/image/0029.png'),
  ((SELECT id FROM bird_family WHERE code='LARIDAE'), 'brown-headed-gull', '棕头鸥', 'Chroicocephalus brunnicephalus', '较常见', '冬候鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='LARIDAE'), 'herring-gull', '银鸥', 'Larus argentatus', '较常见', '冬候鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='CHARADRIIDAE'), 'little-ringed-plover', '金眶鸻', 'Charadrius dubius', '常见', '夏候鸟', '三有名录', 1, ''),
  ((SELECT id FROM bird_family WHERE code='CHARADRIIDAE'), 'kentish-plover', '环颈鸻', 'Charadrius alexandrinus', '较常见', '留鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='SCOLOPACIDAE'), 'common-greenshank', '青脚鹬', 'Tringa nebularia', '较常见', '旅鸟', '三有名录', 1, ''),
  ((SELECT id FROM bird_family WHERE code='SCOLOPACIDAE'), 'green-sandpiper', '白腰草鹬', 'Tringa ochropus', '较常见', '冬候鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='ACCIPITRIDAE'), 'black-kite', '黑鸢', 'Milvus migrans', '较常见', '留鸟', '国家二级', 1, ''),
  ((SELECT id FROM bird_family WHERE code='ACCIPITRIDAE'), 'eurasian-sparrowhawk', '雀鹰', 'Accipiter nisus', '较常见', '冬候鸟', '国家二级', 0, ''),
  ((SELECT id FROM bird_family WHERE code='ACCIPITRIDAE'), 'eastern-buzzard', '普通鵟', 'Buteo japonicus', '较常见', '冬候鸟', '国家二级', 0, ''),
  ((SELECT id FROM bird_family WHERE code='ACCIPITRIDAE'), 'white-tailed-eagle', '白尾海雕', 'Haliaeetus albicilla', '罕见', '冬候鸟', '国家一级', 1, ''),
  ((SELECT id FROM bird_family WHERE code='FALCONIDAE'), 'common-kestrel', '红隼', 'Falco tinnunculus', '常见', '留鸟', '国家二级', 1, '/image/rj_sun.jpg'),
  ((SELECT id FROM bird_family WHERE code='FALCONIDAE'), 'peregrine-falcon', '游隼', 'Falco peregrinus', '较常见', '留鸟', '国家二级', 1, ''),
  ((SELECT id FROM bird_family WHERE code='FALCONIDAE'), 'eurasian-hobby', '燕隼', 'Falco subbuteo', '较常见', '夏候鸟', '国家二级', 0, ''),
  ((SELECT id FROM bird_family WHERE code='STRIGIDAE'), 'eurasian-eagle-owl', '雕鸮', 'Bubo bubo', '较常见', '留鸟', '国家二级', 1, ''),
  ((SELECT id FROM bird_family WHERE code='STRIGIDAE'), 'long-eared-owl', '长耳鸮', 'Asio otus', '较常见', '冬候鸟', '国家二级', 1, ''),
  ((SELECT id FROM bird_family WHERE code='STRIGIDAE'), 'collared-scops-owl', '领角鸮', 'Otus lettia', '较常见', '留鸟', '国家二级', 0, ''),
  ((SELECT id FROM bird_family WHERE code='COLUMBIDAE'), 'spotted-dove', '珠颈斑鸠', 'Spilopelia chinensis', '常见', '留鸟', '三有名录', 1, '/image/rj_banjiu.png'),
  ((SELECT id FROM bird_family WHERE code='COLUMBIDAE'), 'oriental-turtle-dove', '山斑鸠', 'Streptopelia orientalis', '常见', '留鸟', '三有名录', 1, ''),
  ((SELECT id FROM bird_family WHERE code='COLUMBIDAE'), 'hill-pigeon', '岩鸽', 'Columba rupestris', '较常见', '留鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='PHASIANIDAE'), 'common-pheasant', '环颈雉', 'Phasianus colchicus', '常见', '留鸟', '三有名录', 1, ''),
  ((SELECT id FROM bird_family WHERE code='PHASIANIDAE'), 'golden-pheasant', '红腹锦鸡', 'Chrysolophus pictus', '较常见', '留鸟', '国家二级', 1, ''),
  ((SELECT id FROM bird_family WHERE code='PHASIANIDAE'), 'chukar-partridge', '石鸡', 'Alectoris chukar', '较常见', '留鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='RALLIDAE'), 'common-moorhen', '黑水鸡', 'Gallinula chloropus', '常见', '留鸟', '三有名录', 1, ''),
  ((SELECT id FROM bird_family WHERE code='RALLIDAE'), 'eurasian-coot', '白骨顶', 'Fulica atra', '常见', '冬候鸟', '三有名录', 1, ''),
  ((SELECT id FROM bird_family WHERE code='RALLIDAE'), 'brown-cheeked-rail', '普通秧鸡', 'Rallus indicus', '较常见', '旅鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='GRUIDAE'), 'red-crowned-crane', '丹顶鹤', 'Grus japonensis', '少见', '冬候鸟', '国家一级', 1, ''),
  ((SELECT id FROM bird_family WHERE code='GRUIDAE'), 'common-crane', '灰鹤', 'Grus grus', '较常见', '冬候鸟', '国家二级', 1, ''),
  ((SELECT id FROM bird_family WHERE code='ALCEDINIDAE'), 'common-kingfisher', '普通翠鸟', 'Alcedo atthis', '较常见', '留鸟', '三有名录', 1, ''),
  ((SELECT id FROM bird_family WHERE code='ALCEDINIDAE'), 'white-throated-kingfisher', '白胸翡翠', 'Halcyon smyrnensis', '较常见', '留鸟', '国家二级', 0, ''),
  ((SELECT id FROM bird_family WHERE code='PICIDAE'), 'great-spotted-woodpecker', '大斑啄木鸟', 'Dendrocopos major', '常见', '留鸟', '三有名录', 1, ''),
  ((SELECT id FROM bird_family WHERE code='PICIDAE'), 'grey-headed-woodpecker', '灰头绿啄木鸟', 'Picus canus', '较常见', '留鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='PICIDAE'), 'pygmy-woodpecker', '星头啄木鸟', 'Yungipicus canicapillus', '较常见', '留鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='APODIDAE'), 'common-swift', '普通雨燕', 'Apus apus', '常见', '夏候鸟', '三有名录', 1, ''),
  ((SELECT id FROM bird_family WHERE code='APODIDAE'), 'pacific-swift', '白腰雨燕', 'Apus pacificus', '常见', '夏候鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='CUCULIDAE'), 'common-cuckoo', '大杜鹃', 'Cuculus canorus', '常见', '夏候鸟', '三有名录', 1, ''),
  ((SELECT id FROM bird_family WHERE code='CUCULIDAE'), 'indian-cuckoo', '四声杜鹃', 'Cuculus micropterus', '较常见', '夏候鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='CUCULIDAE'), 'asian-koel', '噪鹃', 'Eudynamys scolopaceus', '较常见', '夏候鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='PODICIPEDIDAE'), 'little-grebe', '小䴙䴘', 'Tachybaptus ruficollis', '常见', '留鸟', '三有名录', 1, ''),
  ((SELECT id FROM bird_family WHERE code='PODICIPEDIDAE'), 'great-crested-grebe', '凤头䴙䴘', 'Podiceps cristatus', '较常见', '冬候鸟', '三有名录', 0, ''),
  ((SELECT id FROM bird_family WHERE code='CICONIIDAE'), 'oriental-stork', '东方白鹳', 'Ciconia boyciana', '少见', '冬候鸟', '国家一级', 1, ''),
  ((SELECT id FROM bird_family WHERE code='CICONIIDAE'), 'black-stork', '黑鹳', 'Ciconia nigra', '少见', '冬候鸟', '国家一级', 1, '')
ON DUPLICATE KEY UPDATE
  family_id = VALUES(family_id),
  common_name = VALUES(common_name),
  scientific_name = VALUES(scientific_name),
  common_level = VALUES(common_level),
  residency = VALUES(residency),
  protection_level = VALUES(protection_level),
  representative = VALUES(representative),
  image_url = VALUES(image_url);

UPDATE bird_species
SET genus_name = SUBSTRING_INDEX(scientific_name, ' ', 1)
WHERE genus_name = '';

UPDATE bird_species s
JOIN bird_family f ON f.id = s.family_id
JOIN bird_order o ON o.id = f.order_id
SET s.search_text = CONCAT_WS(' ', s.common_name, s.aliases, s.scientific_name,
                              s.english_name, s.pinyin, s.pinyin_initials, f.name, o.name);

UPDATE bird_species SET pinyin='xique', pinyin_initials='xq' WHERE slug='magpie';
UPDATE bird_species SET pinyin='yelu', pinyin_initials='yl' WHERE slug='night-heron';
UPDATE bird_species SET pinyin='shumague', pinyin_initials='smq' WHERE slug='tree-sparrow';
UPDATE bird_species SET pinyin='dashanque', pinyin_initials='dsq' WHERE slug='great-tit';
UPDATE bird_species SET pinyin='lvtouya', pinyin_initials='lty' WHERE slug='mallard';
UPDATE bird_species SET pinyin='hongzuio', pinyin_initials='hzo' WHERE slug='black-headed-gull';
UPDATE bird_species SET pinyin='baitoubei', pinyin_initials='btb' WHERE slug='light-vented-bulbul';
UPDATE bird_species SET pinyin='hongsun', pinyin_initials='hs' WHERE slug='common-kestrel';

UPDATE bird_species s
JOIN bird_family f ON f.id = s.family_id
JOIN bird_order o ON o.id = f.order_id
SET s.search_text = CONCAT_WS(' ', s.common_name, s.aliases, s.scientific_name,
                              s.english_name, s.pinyin, s.pinyin_initials, f.name, o.name);

INSERT IGNORE INTO bird_species_habitat (species_id, habitat_id)
SELECT s.id, h.id
FROM bird_species s
JOIN bird_family f ON f.id = s.family_id
JOIN bird_order o ON o.id = f.order_id
JOIN bird_habitat h ON h.code IN (
  CASE o.code
    WHEN 'PASSERIFORMES' THEN 'CITY'
    WHEN 'ANSERIFORMES' THEN 'WETLAND'
    WHEN 'PELECANIFORMES' THEN 'WETLAND'
    WHEN 'CHARADRIIFORMES' THEN 'WETLAND'
    WHEN 'ACCIPITRIFORMES' THEN 'MOUNTAIN'
    WHEN 'FALCONIFORMES' THEN 'MOUNTAIN'
    WHEN 'STRIGIFORMES' THEN 'FOREST'
    WHEN 'COLUMBIFORMES' THEN 'CITY'
    WHEN 'GALLIFORMES' THEN 'FOREST'
    WHEN 'GRUIFORMES' THEN 'WETLAND'
    WHEN 'CORACIIFORMES' THEN 'WATER'
    WHEN 'PICIFORMES' THEN 'FOREST'
    WHEN 'APODIFORMES' THEN 'CITY'
    WHEN 'CUCULIFORMES' THEN 'FOREST'
    WHEN 'PODICIPEDIFORMES' THEN 'WATER'
    WHEN 'CICONIIFORMES' THEN 'WETLAND'
  END
);

INSERT IGNORE INTO bird_species_habitat (species_id, habitat_id)
SELECT s.id, h.id
FROM bird_species s
JOIN bird_family f ON f.id = s.family_id
JOIN bird_order o ON o.id = f.order_id
JOIN bird_habitat h ON h.code IN (
  CASE o.code
    WHEN 'PASSERIFORMES' THEN 'FOREST'
    WHEN 'ANSERIFORMES' THEN 'WATER'
    WHEN 'PELECANIFORMES' THEN 'WATER'
    WHEN 'CHARADRIIFORMES' THEN 'WATER'
    WHEN 'ACCIPITRIFORMES' THEN 'FOREST'
    WHEN 'FALCONIFORMES' THEN 'FOREST'
    WHEN 'STRIGIFORMES' THEN 'MOUNTAIN'
    WHEN 'COLUMBIFORMES' THEN 'FARMLAND'
    WHEN 'GALLIFORMES' THEN 'MOUNTAIN'
    WHEN 'GRUIFORMES' THEN 'WATER'
    WHEN 'CORACIIFORMES' THEN 'FOREST'
    WHEN 'PICIFORMES' THEN 'MOUNTAIN'
    WHEN 'APODIFORMES' THEN 'MOUNTAIN'
    WHEN 'CUCULIFORMES' THEN 'FARMLAND'
    WHEN 'PODICIPEDIFORMES' THEN 'WETLAND'
    WHEN 'CICONIIFORMES' THEN 'WATER'
  END
);

INSERT IGNORE INTO bird_species_habitat (species_id, habitat_id)
SELECT s.id, h.id
FROM bird_species s
JOIN bird_family f ON f.id = s.family_id
JOIN bird_order o ON o.id = f.order_id
JOIN bird_habitat h ON (
  (o.code = 'COLUMBIFORMES' AND h.code = 'FOREST')
  OR (o.code = 'GALLIFORMES' AND h.code = 'FARMLAND')
  OR (o.code = 'CHARADRIIFORMES' AND h.code = 'COAST')
  OR (o.code = 'ACCIPITRIFORMES' AND h.code = 'GRASSLAND')
  OR (o.code = 'FALCONIFORMES' AND h.code = 'GRASSLAND')
  OR (o.code = 'PASSERIFORMES' AND f.code = 'PASSERIDAE' AND h.code = 'FARMLAND')
);

-- 10. 物种分节介绍（详情页正文；BirdCatalogService.findArticle 读取）
CREATE TABLE IF NOT EXISTS bird_species_article (
  id          BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  species_id  INT UNSIGNED NOT NULL,
  section     VARCHAR(24)  NOT NULL,
  title       VARCHAR(64)  NOT NULL,
  content     LONGTEXT,
  sort_order  INT          NOT NULL DEFAULT 0,
  created_at  TIMESTAMP    NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at  TIMESTAMP    NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_article_species_section (species_id, section),
  KEY idx_article_species (species_id),
  CONSTRAINT fk_article_species FOREIGN KEY (species_id) REFERENCES bird_species (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 11. 栖息地扩展（2026-12 新增：河流/湖泊/灌丛/高原/荒漠/岛屿）
INSERT INTO bird_habitat (code, name, sort_order) VALUES
  ('RIVER',   '河流', 25),
  ('LAKE',    '湖泊', 27),
  ('SHRUB',   '灌丛', 35),
  ('PLATEAU', '高原', 65),
  ('DESERT',  '荒漠', 75),
  ('ISLAND',  '岛屿', 85)
ON DUPLICATE KEY UPDATE name = VALUES(name), sort_order = VALUES(sort_order);

INSERT IGNORE INTO bird_species_habitat (species_id, habitat_id)
SELECT s.id, h.id FROM bird_species s
JOIN bird_family f ON f.id = s.family_id
JOIN bird_habitat h ON h.code IN (
  CASE f.code
    WHEN 'ALCEDINIDAE' THEN 'RIVER'
    WHEN 'CINCLIDAE' THEN 'RIVER'
    WHEN 'MOTACILLIDAE' THEN 'RIVER'
    WHEN 'ARDEIDAE' THEN 'RIVER'
    WHEN 'PODICIPEDIDAE' THEN 'LAKE'
    WHEN 'ANATIDAE' THEN 'LAKE'
    WHEN 'RALLIDAE' THEN 'LAKE'
    WHEN 'LARIDAE' THEN 'LAKE'
    WHEN 'PHALACROCORACIDAE' THEN 'LAKE'
    WHEN 'MUSCICAPIDAE' THEN 'SHRUB'
    WHEN 'PHYLLOSCOPIDAE' THEN 'SHRUB'
    WHEN 'LEIOTHRICHIDAE' THEN 'SHRUB'
    WHEN 'TIMALIIDAE' THEN 'SHRUB'
    WHEN 'PARIDAE' THEN 'SHRUB'
    WHEN 'ZOSTEROPIDAE' THEN 'SHRUB'
    WHEN 'LANIIDAE' THEN 'SHRUB'
    WHEN 'EMBERIZIDAE' THEN 'SHRUB'
    WHEN 'ALAUDIDAE' THEN 'PLATEAU'
    WHEN 'PRUNELLIDAE' THEN 'PLATEAU'
    WHEN 'PHASIANIDAE' THEN 'PLATEAU'
    WHEN 'PROCELLARIIDAE' THEN 'ISLAND'
    WHEN 'LARIDAE' THEN 'ISLAND'
  END
);

-- 鹟科 / 柳莺科归森林而非灌丛
DELETE sh FROM bird_species_habitat sh
JOIN bird_species s ON s.id = sh.species_id
JOIN bird_family f ON f.id = s.family_id
JOIN bird_habitat h ON h.id = sh.habitat_id
WHERE h.code = 'SHRUB' AND f.code IN ('MUSCICAPIDAE', 'PHYLLOSCOPIDAE');

INSERT IGNORE INTO bird_species_habitat (species_id, habitat_id)
SELECT s.id, h.id FROM bird_species s
JOIN bird_family f ON f.id = s.family_id
JOIN bird_habitat h ON h.code = 'FOREST'
WHERE f.code IN ('MUSCICAPIDAE', 'PHYLLOSCOPIDAE', 'LEIOTHRICHIDAE', 'TIMALIIDAE', 'PARIDAE');

INSERT IGNORE INTO bird_species_habitat (species_id, habitat_id)
SELECT s.id, h.id FROM bird_species s
JOIN bird_family f ON f.id = s.family_id
JOIN bird_habitat h ON h.code = 'SHRUB'
WHERE f.code = 'PRUNELLIDAE';

INSERT IGNORE INTO bird_species_habitat (species_id, habitat_id)
SELECT s.id, h.id FROM bird_species s
JOIN bird_family f ON f.id = s.family_id
JOIN bird_habitat h ON h.code = 'DESERT'
WHERE f.code = 'ALAUDIDAE';
