-- MySQL dump 10.13  Distrib 8.0.41, for Win64 (x86_64)
--
-- Host: localhost    Database: bird_atlas
-- ------------------------------------------------------
-- Server version	8.0.41

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Table structure for table `achievements`
--

DROP TABLE IF EXISTS `achievements`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `achievements` (
  `id` int unsigned NOT NULL AUTO_INCREMENT,
  `user_id` int unsigned NOT NULL,
  `badge_name` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `earned_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_ach` (`user_id`,`badge_name`),
  CONSTRAINT `achievements_ibfk_1` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=21 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `achievements`
--

LOCK TABLES `achievements` WRITE;
/*!40000 ALTER TABLE `achievements` DISABLE KEYS */;
INSERT INTO `achievements` VALUES (1,1,'城市鸟友',NULL),(2,1,'森林专家',NULL),(8,1,'湿地探索者',NULL),(11,1,'猛禽观察者',NULL),(12,1,'百鸟之王',NULL),(13,2,'湿地探索者',NULL),(18,9,'森林专家',NULL),(19,9,'湿地探索者',NULL);
/*!40000 ALTER TABLE `achievements` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `ai_class_catalog`
--

DROP TABLE IF EXISTS `ai_class_catalog`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ai_class_catalog` (
  `id` int unsigned NOT NULL AUTO_INCREMENT,
  `class_index` int NOT NULL,
  `class_name` varchar(160) COLLATE utf8mb4_unicode_ci NOT NULL,
  `scientific_name` varchar(160) COLLATE utf8mb4_unicode_ci NOT NULL,
  `common_name` varchar(160) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `english_name` varchar(160) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `order_name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `family_name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `aliases` text COLLATE utf8mb4_unicode_ci,
  `matched_species_id` int unsigned DEFAULT NULL,
  `review_status` varchar(16) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'PENDING',
  `reviewed_at` timestamp NULL DEFAULT NULL,
  `review_note` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `synced_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_ai_class_index` (`class_index`),
  UNIQUE KEY `uk_ai_class_scientific` (`scientific_name`),
  KEY `idx_ai_class_match` (`matched_species_id`),
  KEY `idx_ai_class_family` (`family_name`),
  KEY `idx_ai_class_review` (`review_status`),
  CONSTRAINT `fk_ai_class_species` FOREIGN KEY (`matched_species_id`) REFERENCES `bird_species` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `ai_class_catalog`
--

LOCK TABLES `ai_class_catalog` WRITE;
/*!40000 ALTER TABLE `ai_class_catalog` DISABLE KEYS */;
/*!40000 ALTER TABLE `ai_class_catalog` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `ai_identification_feedback`
--

DROP TABLE IF EXISTS `ai_identification_feedback`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ai_identification_feedback` (
  `request_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `user_id` int unsigned NOT NULL,
  `result` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `selected_scientific` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `selected_species_id` int unsigned DEFAULT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`request_id`),
  KEY `fk_ai_feedback_user` (`user_id`),
  KEY `fk_ai_feedback_species` (`selected_species_id`),
  CONSTRAINT `fk_ai_feedback_request` FOREIGN KEY (`request_id`) REFERENCES `ai_identification_request` (`request_id`) ON DELETE CASCADE,
  CONSTRAINT `fk_ai_feedback_species` FOREIGN KEY (`selected_species_id`) REFERENCES `bird_species` (`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_ai_feedback_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `ai_identification_feedback`
--

LOCK TABLES `ai_identification_feedback` WRITE;
/*!40000 ALTER TABLE `ai_identification_feedback` DISABLE KEYS */;
/*!40000 ALTER TABLE `ai_identification_feedback` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `ai_identification_request`
--

DROP TABLE IF EXISTS `ai_identification_request`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `ai_identification_request` (
  `request_id` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `user_id` int unsigned NOT NULL,
  `status` varchar(16) COLLATE utf8mb4_unicode_ci NOT NULL,
  `predicted_scientific` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `predicted_name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `model_version` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `threshold` decimal(8,6) NOT NULL DEFAULT '0.000000',
  `latency_ms` int NOT NULL DEFAULT '0',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`request_id`),
  KEY `idx_ai_identification_user_time` (`user_id`,`created_at`),
  CONSTRAINT `fk_ai_identification_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `ai_identification_request`
--

LOCK TABLES `ai_identification_request` WRITE;
/*!40000 ALTER TABLE `ai_identification_request` DISABLE KEYS */;
/*!40000 ALTER TABLE `ai_identification_request` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `auth_security_event`
--

DROP TABLE IF EXISTS `auth_security_event`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `auth_security_event` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `user_id` int unsigned DEFAULT NULL,
  `event_type` varchar(40) COLLATE utf8mb4_unicode_ci NOT NULL,
  `description` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `client_ip` varchar(45) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `user_agent` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_auth_security_event_user_time` (`user_id`,`created_at`),
  CONSTRAINT `fk_auth_security_event_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `auth_security_event`
--

LOCK TABLES `auth_security_event` WRITE;
/*!40000 ALTER TABLE `auth_security_event` DISABLE KEYS */;
INSERT INTO `auth_security_event` VALUES (1,10,'LOGIN_SUCCESS','密码登录成功','0:0:0:0:0:0:0:1','curl/8.13.0','2026-12-05 05:03:18'),(2,10,'LOGIN_SUCCESS','密码登录成功','0:0:0:0:0:0:0:1','curl/8.13.0','2026-12-05 05:03:18'),(3,10,'LOGIN_SUCCESS','密码登录成功','0:0:0:0:0:0:0:1','curl/8.13.0','2026-12-05 05:04:06'),(4,10,'LOGIN_SUCCESS','密码登录成功','0:0:0:0:0:0:0:1','curl/8.13.0','2026-12-05 05:10:25');
/*!40000 ALTER TABLE `auth_security_event` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `auth_session`
--

DROP TABLE IF EXISTS `auth_session`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `auth_session` (
  `session_id` varchar(36) COLLATE utf8mb4_unicode_ci NOT NULL,
  `user_id` int unsigned NOT NULL,
  `client_ip` varchar(45) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `user_agent` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `last_seen_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `expires_at` timestamp NOT NULL,
  `revoked_at` timestamp NULL DEFAULT NULL,
  PRIMARY KEY (`session_id`),
  KEY `idx_auth_session_user_active` (`user_id`,`revoked_at`,`expires_at`),
  CONSTRAINT `fk_auth_session_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `auth_session`
--

LOCK TABLES `auth_session` WRITE;
/*!40000 ALTER TABLE `auth_session` DISABLE KEYS */;
INSERT INTO `auth_session` VALUES ('1d9b9c3a-c269-41d7-aa91-d4e437fa454e',10,'0:0:0:0:0:0:0:1','curl/8.13.0','2026-12-05 05:04:06','2026-12-05 05:04:06','2026-12-12 05:04:06',NULL),('3d5da513-fbe2-461f-b5c6-da9dbf5a8034',10,'0:0:0:0:0:0:0:1','curl/8.13.0','2026-12-05 05:03:18','2026-12-05 05:03:18','2026-12-12 05:03:19',NULL),('6a52c852-194e-47c5-a1e6-e11e7fe70814',10,'0:0:0:0:0:0:0:1','curl/8.13.0','2026-12-05 05:10:25','2026-12-05 05:10:25','2026-12-12 05:10:25',NULL),('ee1e1dc0-a6c6-49e4-a5f4-f4225c890272',10,'0:0:0:0:0:0:0:1','curl/8.13.0','2026-12-05 05:03:18','2026-12-05 05:03:18','2026-12-12 05:03:19',NULL);
/*!40000 ALTER TABLE `auth_session` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `bird_family`
--

DROP TABLE IF EXISTS `bird_family`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `bird_family` (
  `id` int unsigned NOT NULL AUTO_INCREMENT,
  `order_id` int unsigned NOT NULL,
  `code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `scientific_name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `sort_order` int NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_bird_family_code` (`code`),
  KEY `idx_bird_family_order` (`order_id`),
  CONSTRAINT `fk_bird_family_order` FOREIGN KEY (`order_id`) REFERENCES `bird_order` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=35 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `bird_family`
--

LOCK TABLES `bird_family` WRITE;
/*!40000 ALTER TABLE `bird_family` DISABLE KEYS */;
INSERT INTO `bird_family` VALUES (1,1,'CORVIDAE','鸦科','Corvidae',10),(2,1,'PARIDAE','山雀科','Paridae',20),(3,1,'HIRUNDINIDAE','燕科','Hirundinidae',30),(4,1,'PASSERIDAE','麻雀科','Passeridae',40),(5,1,'MUSCICAPIDAE','鹟科','Muscicapidae',50),(6,1,'TURDIDAE','鸫科','Turdidae',60),(7,1,'MOTACILLIDAE','鹡鸰科','Motacillidae',70),(8,1,'LANIIDAE','伯劳科','Laniidae',80),(9,1,'STURNIDAE','椋鸟科','Sturnidae',90),(10,1,'LEIOTHRICHIDAE','噪鹛科','Leiothrichidae',100),(11,1,'AEGITHALIDAE','长尾山雀科','Aegithalidae',110),(12,1,'PHYLLOSCOPIDAE','柳莺科','Phylloscopidae',120),(13,1,'FRINGILLIDAE','燕雀科','Fringillidae',130),(14,1,'EMBERIZIDAE','鹀科','Emberizidae',140),(15,1,'PYCNONOTIDAE','鹎科','Pycnonotidae',150),(16,2,'ANATIDAE','鸭科','Anatidae',10),(17,3,'ARDEIDAE','鹭科','Ardeidae',10),(18,3,'THRESKIORNITHIDAE','鹮科','Threskiornithidae',20),(19,4,'LARIDAE','鸥科','Laridae',10),(20,4,'CHARADRIIDAE','鸻科','Charadriidae',20),(21,4,'SCOLOPACIDAE','鹬科','Scolopacidae',30),(22,5,'ACCIPITRIDAE','鹰科','Accipitridae',10),(23,6,'FALCONIDAE','隼科','Falconidae',10),(24,7,'STRIGIDAE','鸱鸮科','Strigidae',10),(25,8,'COLUMBIDAE','鸠鸽科','Columbidae',10),(26,9,'PHASIANIDAE','雉科','Phasianidae',10),(27,10,'RALLIDAE','秧鸡科','Rallidae',10),(28,10,'GRUIDAE','鹤科','Gruidae',20),(29,11,'ALCEDINIDAE','翠鸟科','Alcedinidae',10),(30,12,'PICIDAE','啄木鸟科','Picidae',10),(31,13,'APODIDAE','雨燕科','Apodidae',10),(32,14,'CUCULIDAE','杜鹃科','Cuculidae',10),(33,15,'PODICIPEDIDAE','䴙䴘科','Podicipedidae',10),(34,16,'CICONIIDAE','鹳科','Ciconiidae',10);
/*!40000 ALTER TABLE `bird_family` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `bird_habitat`
--

DROP TABLE IF EXISTS `bird_habitat`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `bird_habitat` (
  `id` int unsigned NOT NULL AUTO_INCREMENT,
  `code` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `name` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `sort_order` int NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_bird_habitat_code` (`code`)
) ENGINE=InnoDB AUTO_INCREMENT=9 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `bird_habitat`
--

LOCK TABLES `bird_habitat` WRITE;
/*!40000 ALTER TABLE `bird_habitat` DISABLE KEYS */;
INSERT INTO `bird_habitat` VALUES (1,'WETLAND','湿地',10),(2,'WATER','水域',20),(3,'FOREST','森林',30),(4,'CITY','城市',40),(5,'FARMLAND','农田',50),(6,'GRASSLAND','草原',60),(7,'MOUNTAIN','山地',70),(8,'COAST','海岸',80);
/*!40000 ALTER TABLE `bird_habitat` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `bird_observations`
--

DROP TABLE IF EXISTS `bird_observations`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `bird_observations` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `user_id` int unsigned NOT NULL,
  `species_id` int unsigned NOT NULL,
  `session_id` bigint unsigned DEFAULT NULL,
  `observed_at` date NOT NULL,
  `location` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `quantity` int unsigned NOT NULL DEFAULT '1',
  `note` varchar(500) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `photo_url` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_bird_observations_user_time` (`user_id`,`observed_at`),
  KEY `idx_bird_observations_species` (`species_id`),
  KEY `idx_bird_observations_session` (`session_id`),
  CONSTRAINT `fk_bird_observations_session` FOREIGN KEY (`session_id`) REFERENCES `birding_sessions` (`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_bird_observations_species` FOREIGN KEY (`species_id`) REFERENCES `bird_species` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_bird_observations_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `bird_observations`
--

LOCK TABLES `bird_observations` WRITE;
/*!40000 ALTER TABLE `bird_observations` DISABLE KEYS */;
/*!40000 ALTER TABLE `bird_observations` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `bird_order`
--

DROP TABLE IF EXISTS `bird_order`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `bird_order` (
  `id` int unsigned NOT NULL AUTO_INCREMENT,
  `code` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `scientific_name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `sort_order` int NOT NULL DEFAULT '0',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_bird_order_code` (`code`)
) ENGINE=InnoDB AUTO_INCREMENT=17 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `bird_order`
--

LOCK TABLES `bird_order` WRITE;
/*!40000 ALTER TABLE `bird_order` DISABLE KEYS */;
INSERT INTO `bird_order` VALUES (1,'PASSERIFORMES','雀形目','Passeriformes',10),(2,'ANSERIFORMES','雁形目','Anseriformes',20),(3,'PELECANIFORMES','鹈形目','Pelecaniformes',30),(4,'CHARADRIIFORMES','鸻形目','Charadriiformes',40),(5,'ACCIPITRIFORMES','鹰形目','Accipitriformes',50),(6,'FALCONIFORMES','隼形目','Falconiformes',60),(7,'STRIGIFORMES','鸮形目','Strigiformes',70),(8,'COLUMBIFORMES','鸽形目','Columbiformes',80),(9,'GALLIFORMES','鸡形目','Galliformes',90),(10,'GRUIFORMES','鹤形目','Gruiformes',100),(11,'CORACIIFORMES','佛法僧目','Coraciiformes',110),(12,'PICIFORMES','啄木鸟目','Piciformes',120),(13,'APODIFORMES','雨燕目','Apodiformes',130),(14,'CUCULIFORMES','鹃形目','Cuculiformes',140),(15,'PODICIPEDIFORMES','䴙䴘目','Podicipediformes',150),(16,'CICONIIFORMES','鹳形目','Ciconiiformes',160);
/*!40000 ALTER TABLE `bird_order` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `bird_photo`
--

DROP TABLE IF EXISTS `bird_photo`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `bird_photo` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `species_id` int unsigned NOT NULL,
  `uploaded_by` int unsigned DEFAULT NULL,
  `source_type` varchar(24) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'OFFICIAL',
  `source_observation_id` bigint unsigned DEFAULT NULL,
  `image_url` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `thumbnail_url` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `caption` varchar(300) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `photographer` varchar(80) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `observed_at` date DEFAULT NULL,
  `location` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `visibility` varchar(16) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'PUBLIC',
  `review_status` varchar(16) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'APPROVED',
  `is_cover` tinyint(1) NOT NULL DEFAULT '0',
  `sort_order` int NOT NULL DEFAULT '0',
  `width` int NOT NULL DEFAULT '0',
  `height` int NOT NULL DEFAULT '0',
  `file_size` bigint unsigned NOT NULL DEFAULT '0',
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_bird_photo_url` (`species_id`,`image_url`),
  KEY `idx_bird_photo_gallery` (`species_id`,`visibility`,`review_status`,`is_cover`,`sort_order`,`created_at`),
  KEY `idx_bird_photo_review` (`review_status`,`created_at`),
  KEY `idx_bird_photo_uploader` (`uploaded_by`,`created_at`),
  KEY `fk_bird_photo_observation` (`source_observation_id`),
  CONSTRAINT `fk_bird_photo_observation` FOREIGN KEY (`source_observation_id`) REFERENCES `bird_observations` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_bird_photo_species` FOREIGN KEY (`species_id`) REFERENCES `bird_species` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_bird_photo_user` FOREIGN KEY (`uploaded_by`) REFERENCES `users` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB AUTO_INCREMENT=277 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `bird_photo`
--

LOCK TABLES `bird_photo` WRITE;
/*!40000 ALTER TABLE `bird_photo` DISABLE KEYS */;
INSERT INTO `bird_photo` VALUES (16,1,NULL,'OFFICIAL',NULL,'/image/species/magpie/1.jpg','/image/species/magpie/1.jpg','喜鹊 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1280,619,161693,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(17,1,NULL,'OFFICIAL',NULL,'/image/species/magpie/2.jpg','/image/species/magpie/2.jpg','喜鹊 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1024,586,163805,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(18,1,NULL,'OFFICIAL',NULL,'/image/species/magpie/3.jpg','/image/species/magpie/3.jpg','喜鹊 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1024,745,77962,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(19,2,NULL,'OFFICIAL',NULL,'/image/species/azure-winged-magpie/1.jpg','/image/species/azure-winged-magpie/1.jpg','灰喜鹊 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,916,136339,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(20,2,NULL,'OFFICIAL',NULL,'/image/species/azure-winged-magpie/2.jpg','/image/species/azure-winged-magpie/2.jpg','灰喜鹊 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1500,872,144507,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(21,2,NULL,'OFFICIAL',NULL,'/image/species/azure-winged-magpie/3.jpg','/image/species/azure-winged-magpie/3.jpg','灰喜鹊 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1024,880,203055,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(22,3,NULL,'OFFICIAL',NULL,'/image/species/large-billed-crow/1.jpg','/image/species/large-billed-crow/1.jpg','大嘴乌鸦 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,917,113381,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(23,3,NULL,'OFFICIAL',NULL,'/image/species/large-billed-crow/2.jpg','/image/species/large-billed-crow/2.jpg','大嘴乌鸦 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,917,221364,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(24,3,NULL,'OFFICIAL',NULL,'/image/species/large-billed-crow/3.jpg','/image/species/large-billed-crow/3.jpg','大嘴乌鸦 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,917,188683,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(25,4,NULL,'OFFICIAL',NULL,'/image/species/great-tit/1.jpg','/image/species/great-tit/1.jpg','大山雀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1200,423553,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(26,4,NULL,'OFFICIAL',NULL,'/image/species/great-tit/2.jpg','/image/species/great-tit/2.jpg','大山雀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,1200,420183,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(27,4,NULL,'OFFICIAL',NULL,'/image/species/great-tit/3.jpg','/image/species/great-tit/3.jpg','大山雀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,1200,395485,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(28,5,NULL,'OFFICIAL',NULL,'/image/species/marsh-tit/1.jpg','/image/species/marsh-tit/1.jpg','沼泽山雀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,917,77754,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(29,5,NULL,'OFFICIAL',NULL,'/image/species/marsh-tit/2.jpg','/image/species/marsh-tit/2.jpg','沼泽山雀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,935,154102,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(30,5,NULL,'OFFICIAL',NULL,'/image/species/marsh-tit/3.jpg','/image/species/marsh-tit/3.jpg','沼泽山雀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,1032,239833,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(31,6,NULL,'OFFICIAL',NULL,'/image/species/yellow-bellied-tit/1.jpg','/image/species/yellow-bellied-tit/1.jpg','黄腹山雀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1536,2048,838077,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(32,6,NULL,'OFFICIAL',NULL,'/image/species/yellow-bellied-tit/2.jpg','/image/species/yellow-bellied-tit/2.jpg','黄腹山雀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,1200,190504,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(33,6,NULL,'OFFICIAL',NULL,'/image/species/yellow-bellied-tit/3.jpg','/image/species/yellow-bellied-tit/3.jpg','黄腹山雀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,1070,208281,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(34,7,NULL,'OFFICIAL',NULL,'/image/species/barn-swallow/1.jpg','/image/species/barn-swallow/1.jpg','家燕 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,922,83381,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(35,7,NULL,'OFFICIAL',NULL,'/image/species/barn-swallow/2.jpg','/image/species/barn-swallow/2.jpg','家燕 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,1165,128090,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(36,7,NULL,'OFFICIAL',NULL,'/image/species/barn-swallow/3.jpg','/image/species/barn-swallow/3.jpg','家燕 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,1115,175947,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(37,8,NULL,'OFFICIAL',NULL,'/image/species/red-rumped-swallow/1.jpg','/image/species/red-rumped-swallow/1.jpg','金腰燕 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,916,91787,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(38,8,NULL,'OFFICIAL',NULL,'/image/species/red-rumped-swallow/2.jpg','/image/species/red-rumped-swallow/2.jpg','金腰燕 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,1519,235445,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(39,8,NULL,'OFFICIAL',NULL,'/image/species/red-rumped-swallow/3.jpg','/image/species/red-rumped-swallow/3.jpg','金腰燕 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1024,587,136454,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(40,9,NULL,'OFFICIAL',NULL,'/image/species/tree-sparrow/1.jpg','/image/species/tree-sparrow/1.jpg','树麻雀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1115,283850,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(41,9,NULL,'OFFICIAL',NULL,'/image/species/tree-sparrow/2.jpg','/image/species/tree-sparrow/2.jpg','树麻雀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1024,587,127135,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(42,9,NULL,'OFFICIAL',NULL,'/image/species/tree-sparrow/3.jpg','/image/species/tree-sparrow/3.jpg','树麻雀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1200,1548,332400,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(43,10,NULL,'OFFICIAL',NULL,'/image/species/russet-sparrow/1.jpg','/image/species/russet-sparrow/1.jpg','山麻雀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1200,206717,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(44,10,NULL,'OFFICIAL',NULL,'/image/species/russet-sparrow/2.jpg','/image/species/russet-sparrow/2.jpg','山麻雀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,1200,272680,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(45,10,NULL,'OFFICIAL',NULL,'/image/species/russet-sparrow/3.jpg','/image/species/russet-sparrow/3.jpg','山麻雀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1536,2048,525174,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(46,11,NULL,'OFFICIAL',NULL,'/image/species/red-tailed-water-redstart/1.jpg','/image/species/red-tailed-water-redstart/1.jpg','红尾水鸲 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1600,645754,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(47,11,NULL,'OFFICIAL',NULL,'/image/species/red-tailed-water-redstart/2.jpg','/image/species/red-tailed-water-redstart/2.jpg','红尾水鸲 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,1600,648359,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(48,11,NULL,'OFFICIAL',NULL,'/image/species/red-tailed-water-redstart/3.jpg','/image/species/red-tailed-water-redstart/3.jpg','红尾水鸲 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,1600,682637,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(49,12,NULL,'OFFICIAL',NULL,'/image/species/daurian-redstart/1.jpg','/image/species/daurian-redstart/1.jpg','北红尾鸲 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1600,431257,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(50,12,NULL,'OFFICIAL',NULL,'/image/species/daurian-redstart/2.jpg','/image/species/daurian-redstart/2.jpg','北红尾鸲 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,1204,156874,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(51,12,NULL,'OFFICIAL',NULL,'/image/species/daurian-redstart/3.jpg','/image/species/daurian-redstart/3.jpg','北红尾鸲 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,1204,234355,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(52,13,NULL,'OFFICIAL',NULL,'/image/species/himalayan-redstart/1.jpg','/image/species/himalayan-redstart/1.jpg','红胁蓝尾鸲 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1142,1375,463854,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(53,13,NULL,'OFFICIAL',NULL,'/image/species/himalayan-redstart/2.jpg','/image/species/himalayan-redstart/2.jpg','红胁蓝尾鸲 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,961,213445,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(54,13,NULL,'OFFICIAL',NULL,'/image/species/himalayan-redstart/3.jpg','/image/species/himalayan-redstart/3.jpg','红胁蓝尾鸲 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1080,1393,122745,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(55,14,NULL,'OFFICIAL',NULL,'/image/species/chinese-blackbird/1.jpg','/image/species/chinese-blackbird/1.jpg','乌鸫 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1375,262431,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(56,14,NULL,'OFFICIAL',NULL,'/image/species/chinese-blackbird/2.jpg','/image/species/chinese-blackbird/2.jpg','乌鸫 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,916,188996,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(57,14,NULL,'OFFICIAL',NULL,'/image/species/chinese-blackbird/3.jpg','/image/species/chinese-blackbird/3.jpg','乌鸫 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,2064,230041,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(58,15,NULL,'OFFICIAL',NULL,'/image/species/grey-backed-thrush/1.jpg','/image/species/grey-backed-thrush/1.jpg','灰背鸫 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1031,343902,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(59,15,NULL,'OFFICIAL',NULL,'/image/species/grey-backed-thrush/2.jpg','/image/species/grey-backed-thrush/2.jpg','灰背鸫 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,1031,309098,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(60,15,NULL,'OFFICIAL',NULL,'/image/species/grey-backed-thrush/3.jpg','/image/species/grey-backed-thrush/3.jpg','灰背鸫 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,1031,254432,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(61,16,NULL,'OFFICIAL',NULL,'/image/species/naumanns-thrush/1.jpg','/image/species/naumanns-thrush/1.jpg','红尾斑鸫 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1080,674,99827,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(62,16,NULL,'OFFICIAL',NULL,'/image/species/naumanns-thrush/2.jpg','/image/species/naumanns-thrush/2.jpg','红尾斑鸫 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1080,666,96642,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(63,16,NULL,'OFFICIAL',NULL,'/image/species/naumanns-thrush/3.jpg','/image/species/naumanns-thrush/3.jpg','红尾斑鸫 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1080,674,99825,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(64,17,NULL,'OFFICIAL',NULL,'/image/species/white-wagtail/1.jpg','/image/species/white-wagtail/1.jpg','白鹡鸰 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1015,185617,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(65,17,NULL,'OFFICIAL',NULL,'/image/species/white-wagtail/2.jpg','/image/species/white-wagtail/2.jpg','白鹡鸰 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1500,860,251083,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(66,17,NULL,'OFFICIAL',NULL,'/image/species/white-wagtail/3.jpg','/image/species/white-wagtail/3.jpg','白鹡鸰 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1500,860,264700,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(67,18,NULL,'OFFICIAL',NULL,'/image/species/eastern-yellow-wagtail/1.jpg','/image/species/eastern-yellow-wagtail/1.jpg','黄鹡鸰 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,927,261200,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(68,18,NULL,'OFFICIAL',NULL,'/image/species/eastern-yellow-wagtail/2.jpg','/image/species/eastern-yellow-wagtail/2.jpg','黄鹡鸰 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1200,688,112928,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(69,18,NULL,'OFFICIAL',NULL,'/image/species/eastern-yellow-wagtail/3.jpg','/image/species/eastern-yellow-wagtail/3.jpg','黄鹡鸰 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,1031,191192,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(70,19,NULL,'OFFICIAL',NULL,'/image/species/long-tailed-shrike/1.jpg','/image/species/long-tailed-shrike/1.jpg','棕背伯劳 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,946,91164,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(71,19,NULL,'OFFICIAL',NULL,'/image/species/long-tailed-shrike/2.jpg','/image/species/long-tailed-shrike/2.jpg','棕背伯劳 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,917,158330,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(72,19,NULL,'OFFICIAL',NULL,'/image/species/long-tailed-shrike/3.jpg','/image/species/long-tailed-shrike/3.jpg','棕背伯劳 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,1101,175335,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(73,20,NULL,'OFFICIAL',NULL,'/image/species/brown-shrike/1.jpg','/image/species/brown-shrike/1.jpg','红尾伯劳 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,917,130993,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(74,20,NULL,'OFFICIAL',NULL,'/image/species/brown-shrike/2.jpg','/image/species/brown-shrike/2.jpg','红尾伯劳 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,1075,253031,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(75,20,NULL,'OFFICIAL',NULL,'/image/species/brown-shrike/3.jpg','/image/species/brown-shrike/3.jpg','红尾伯劳 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,1032,230379,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(76,21,NULL,'OFFICIAL',NULL,'/image/species/crested-myna/1.jpg','/image/species/crested-myna/1.jpg','八哥 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,917,134937,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(77,21,NULL,'OFFICIAL',NULL,'/image/species/crested-myna/2.jpg','/image/species/crested-myna/2.jpg','八哥 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1005,648,56687,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(78,21,NULL,'OFFICIAL',NULL,'/image/species/crested-myna/3.jpg','/image/species/crested-myna/3.jpg','八哥 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1024,587,123209,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(79,22,NULL,'OFFICIAL',NULL,'/image/species/red-billed-starling/1.jpg','/image/species/red-billed-starling/1.jpg','丝光椋鸟 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1834,302141,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(80,22,NULL,'OFFICIAL',NULL,'/image/species/red-billed-starling/2.jpg','/image/species/red-billed-starling/2.jpg','丝光椋鸟 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1200,931,194913,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(81,22,NULL,'OFFICIAL',NULL,'/image/species/red-billed-starling/3.jpg','/image/species/red-billed-starling/3.jpg','丝光椋鸟 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1200,719,256461,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(82,23,NULL,'OFFICIAL',NULL,'/image/species/chinese-hwamei/1.jpg','/image/species/chinese-hwamei/1.jpg','画眉 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1020,880,173168,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(83,23,NULL,'OFFICIAL',NULL,'/image/species/chinese-hwamei/2.jpg','/image/species/chinese-hwamei/2.jpg','画眉 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1024,846,270383,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(84,23,NULL,'OFFICIAL',NULL,'/image/species/chinese-hwamei/3.jpg','/image/species/chinese-hwamei/3.jpg','画眉 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1024,601,122601,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(85,24,NULL,'OFFICIAL',NULL,'/image/species/white-browed-laughingthrush/1.jpg','/image/species/white-browed-laughingthrush/1.jpg','白颊噪鹛 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1075,1386,191965,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(86,24,NULL,'OFFICIAL',NULL,'/image/species/white-browed-laughingthrush/2.jpg','/image/species/white-browed-laughingthrush/2.jpg','白颊噪鹛 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1200,1032,184398,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(87,24,NULL,'OFFICIAL',NULL,'/image/species/white-browed-laughingthrush/3.jpg','/image/species/white-browed-laughingthrush/3.jpg','白颊噪鹛 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1000,860,128572,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(88,25,NULL,'OFFICIAL',NULL,'/image/species/silver-throated-bushtit/1.jpg','/image/species/silver-throated-bushtit/1.jpg','银喉长尾山雀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,911,144044,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(89,25,NULL,'OFFICIAL',NULL,'/image/species/silver-throated-bushtit/2.jpg','/image/species/silver-throated-bushtit/2.jpg','银喉长尾山雀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1350,774,177128,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(90,25,NULL,'OFFICIAL',NULL,'/image/species/silver-throated-bushtit/3.jpg','/image/species/silver-throated-bushtit/3.jpg','银喉长尾山雀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1200,774,509110,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(91,26,NULL,'OFFICIAL',NULL,'/image/species/yellow-browed-warbler/1.jpg','/image/species/yellow-browed-warbler/1.jpg','黄腰柳莺 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1446,1116,206636,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(92,26,NULL,'OFFICIAL',NULL,'/image/species/yellow-browed-warbler/2.jpg','/image/species/yellow-browed-warbler/2.jpg','黄腰柳莺 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,929,260320,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(93,26,NULL,'OFFICIAL',NULL,'/image/species/yellow-browed-warbler/3.jpg','/image/species/yellow-browed-warbler/3.jpg','黄腰柳莺 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1200,580,95515,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(94,27,NULL,'OFFICIAL',NULL,'/image/species/dusky-warbler/1.jpg','/image/species/dusky-warbler/1.jpg','褐柳莺 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1108,158644,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(95,27,NULL,'OFFICIAL',NULL,'/image/species/dusky-warbler/2.jpg','/image/species/dusky-warbler/2.jpg','褐柳莺 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,1031,204360,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(96,27,NULL,'OFFICIAL',NULL,'/image/species/dusky-warbler/3.jpg','/image/species/dusky-warbler/3.jpg','褐柳莺 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1280,1578,308642,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(97,28,NULL,'OFFICIAL',NULL,'/image/species/oriental-greenfinch/1.jpg','/image/species/oriental-greenfinch/1.jpg','金翅雀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1375,265777,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(98,28,NULL,'OFFICIAL',NULL,'/image/species/oriental-greenfinch/2.jpg','/image/species/oriental-greenfinch/2.jpg','金翅雀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,917,160087,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(99,28,NULL,'OFFICIAL',NULL,'/image/species/oriental-greenfinch/3.jpg','/image/species/oriental-greenfinch/3.jpg','金翅雀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,985,288306,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(100,29,NULL,'OFFICIAL',NULL,'/image/species/brambling/1.jpg','/image/species/brambling/1.jpg','燕雀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,917,326029,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(101,29,NULL,'OFFICIAL',NULL,'/image/species/brambling/2.jpg','/image/species/brambling/2.jpg','燕雀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,1032,536924,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(102,29,NULL,'OFFICIAL',NULL,'/image/species/brambling/3.jpg','/image/species/brambling/3.jpg','燕雀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,917,179725,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(103,30,NULL,'OFFICIAL',NULL,'/image/species/black-faced-bunting/1.jpg','/image/species/black-faced-bunting/1.jpg','灰头鹀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,917,122712,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(104,30,NULL,'OFFICIAL',NULL,'/image/species/black-faced-bunting/2.jpg','/image/species/black-faced-bunting/2.jpg','灰头鹀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,1834,355347,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(105,30,NULL,'OFFICIAL',NULL,'/image/species/black-faced-bunting/3.jpg','/image/species/black-faced-bunting/3.jpg','灰头鹀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,1031,241169,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(106,31,NULL,'OFFICIAL',NULL,'/image/species/tristrams-bunting/1.jpg','/image/species/tristrams-bunting/1.jpg','白眉鹀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,917,277516,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(107,31,NULL,'OFFICIAL',NULL,'/image/species/tristrams-bunting/2.jpg','/image/species/tristrams-bunting/2.jpg','白眉鹀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,859,191763,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(108,31,NULL,'OFFICIAL',NULL,'/image/species/tristrams-bunting/3.jpg','/image/species/tristrams-bunting/3.jpg','白眉鹀 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1080,828,133566,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(109,32,NULL,'OFFICIAL',NULL,'/image/species/light-vented-bulbul/1.jpg','/image/species/light-vented-bulbul/1.jpg','白头鹎 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1269,291818,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(110,32,NULL,'OFFICIAL',NULL,'/image/species/light-vented-bulbul/2.jpg','/image/species/light-vented-bulbul/2.jpg','白头鹎 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,1200,103363,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(111,32,NULL,'OFFICIAL',NULL,'/image/species/light-vented-bulbul/3.jpg','/image/species/light-vented-bulbul/3.jpg','白头鹎 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1536,2048,564350,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(112,33,NULL,'OFFICIAL',NULL,'/image/species/red-whiskered-bulbul/1.jpg','/image/species/red-whiskered-bulbul/1.jpg','红耳鹎 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1600,375525,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(113,33,NULL,'OFFICIAL',NULL,'/image/species/red-whiskered-bulbul/2.jpg','/image/species/red-whiskered-bulbul/2.jpg','红耳鹎 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,1716,451671,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(114,33,NULL,'OFFICIAL',NULL,'/image/species/red-whiskered-bulbul/3.jpg','/image/species/red-whiskered-bulbul/3.jpg','红耳鹎 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,1328,260920,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(115,34,NULL,'OFFICIAL',NULL,'/image/species/mallard/1.jpg','/image/species/mallard/1.jpg','绿头鸭 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,916,240163,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(116,34,NULL,'OFFICIAL',NULL,'/image/species/mallard/2.jpg','/image/species/mallard/2.jpg','绿头鸭 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1500,860,135940,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(117,34,NULL,'OFFICIAL',NULL,'/image/species/mallard/3.jpg','/image/species/mallard/3.jpg','绿头鸭 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1024,880,126795,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(118,35,NULL,'OFFICIAL',NULL,'/image/species/eastern-spot-billed-duck/1.jpg','/image/species/eastern-spot-billed-duck/1.jpg','斑嘴鸭 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1200,241101,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(119,35,NULL,'OFFICIAL',NULL,'/image/species/eastern-spot-billed-duck/2.jpg','/image/species/eastern-spot-billed-duck/2.jpg','斑嘴鸭 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1024,768,125634,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(120,35,NULL,'OFFICIAL',NULL,'/image/species/eastern-spot-billed-duck/3.jpg','/image/species/eastern-spot-billed-duck/3.jpg','斑嘴鸭 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,880,210649,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(121,36,NULL,'OFFICIAL',NULL,'/image/species/mandarin-duck/1.jpg','/image/species/mandarin-duck/1.jpg','鸳鸯 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,929,237757,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(122,36,NULL,'OFFICIAL',NULL,'/image/species/mandarin-duck/2.jpg','/image/species/mandarin-duck/2.jpg','鸳鸯 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,917,143951,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(123,36,NULL,'OFFICIAL',NULL,'/image/species/mandarin-duck/3.jpg','/image/species/mandarin-duck/3.jpg','鸳鸯 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1024,880,224083,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(124,37,NULL,'OFFICIAL',NULL,'/image/species/swan-goose/1.jpg','/image/species/swan-goose/1.jpg','鸿雁 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,917,110158,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(125,37,NULL,'OFFICIAL',NULL,'/image/species/swan-goose/2.jpg','/image/species/swan-goose/2.jpg','鸿雁 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,917,160741,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(126,37,NULL,'OFFICIAL',NULL,'/image/species/swan-goose/3.jpg','/image/species/swan-goose/3.jpg','鸿雁 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,1008,248757,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(127,38,NULL,'OFFICIAL',NULL,'/image/species/ruddy-shelduck/1.jpg','/image/species/ruddy-shelduck/1.jpg','赤麻鸭 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1031,455264,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(128,38,NULL,'OFFICIAL',NULL,'/image/species/ruddy-shelduck/2.jpg','/image/species/ruddy-shelduck/2.jpg','赤麻鸭 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,917,422277,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(129,38,NULL,'OFFICIAL',NULL,'/image/species/ruddy-shelduck/3.jpg','/image/species/ruddy-shelduck/3.jpg','赤麻鸭 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,916,417428,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(130,39,NULL,'OFFICIAL',NULL,'/image/species/night-heron/1.jpg','/image/species/night-heron/1.jpg','夜鹭 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,844,116335,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(131,39,NULL,'OFFICIAL',NULL,'/image/species/night-heron/2.jpg','/image/species/night-heron/2.jpg','夜鹭 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,926,190291,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(132,39,NULL,'OFFICIAL',NULL,'/image/species/night-heron/3.jpg','/image/species/night-heron/3.jpg','夜鹭 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,948,218124,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(133,40,NULL,'OFFICIAL',NULL,'/image/species/grey-heron/1.jpg','/image/species/grey-heron/1.jpg','苍鹭 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1064,139575,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(134,40,NULL,'OFFICIAL',NULL,'/image/species/grey-heron/2.jpg','/image/species/grey-heron/2.jpg','苍鹭 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1584,860,185302,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(135,40,NULL,'OFFICIAL',NULL,'/image/species/grey-heron/3.jpg','/image/species/grey-heron/3.jpg','苍鹭 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1499,860,248217,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(136,41,NULL,'OFFICIAL',NULL,'/image/species/little-egret/1.jpg','/image/species/little-egret/1.jpg','白鹭 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,917,95044,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(137,41,NULL,'OFFICIAL',NULL,'/image/species/little-egret/2.jpg','/image/species/little-egret/2.jpg','白鹭 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,917,164018,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(138,41,NULL,'OFFICIAL',NULL,'/image/species/little-egret/3.jpg','/image/species/little-egret/3.jpg','白鹭 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1200,1016,103931,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(139,42,NULL,'OFFICIAL',NULL,'/image/species/chinese-pond-heron/1.jpg','/image/species/chinese-pond-heron/1.jpg','池鹭 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,937,177746,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(140,42,NULL,'OFFICIAL',NULL,'/image/species/chinese-pond-heron/2.jpg','/image/species/chinese-pond-heron/2.jpg','池鹭 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,917,140922,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(141,42,NULL,'OFFICIAL',NULL,'/image/species/chinese-pond-heron/3.jpg','/image/species/chinese-pond-heron/3.jpg','池鹭 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,1182,231139,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(142,43,NULL,'OFFICIAL',NULL,'/image/species/cattle-egret/1.jpg','/image/species/cattle-egret/1.jpg','牛背鹭 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,947,138096,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(143,43,NULL,'OFFICIAL',NULL,'/image/species/cattle-egret/2.jpg','/image/species/cattle-egret/2.jpg','牛背鹭 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,1065,164239,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(144,43,NULL,'OFFICIAL',NULL,'/image/species/cattle-egret/3.jpg','/image/species/cattle-egret/3.jpg','牛背鹭 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,1744,310501,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(145,44,NULL,'OFFICIAL',NULL,'/image/species/crested-ibis/1.jpg','/image/species/crested-ibis/1.jpg','朱鹮 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1024,1320,119928,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(146,44,NULL,'OFFICIAL',NULL,'/image/species/crested-ibis/2.jpg','/image/species/crested-ibis/2.jpg','朱鹮 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1024,756,136595,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(147,44,NULL,'OFFICIAL',NULL,'/image/species/crested-ibis/3.jpg','/image/species/crested-ibis/3.jpg','朱鹮 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1024,1320,201261,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(148,45,NULL,'OFFICIAL',NULL,'/image/species/eurasian-spoonbill/1.jpg','/image/species/eurasian-spoonbill/1.jpg','白琵鹭 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,855,183272,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(149,45,NULL,'OFFICIAL',NULL,'/image/species/eurasian-spoonbill/2.jpg','/image/species/eurasian-spoonbill/2.jpg','白琵鹭 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,784,184157,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(150,45,NULL,'OFFICIAL',NULL,'/image/species/eurasian-spoonbill/3.jpg','/image/species/eurasian-spoonbill/3.jpg','白琵鹭 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,915,180910,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(151,46,NULL,'OFFICIAL',NULL,'/image/species/black-headed-gull/1.jpg','/image/species/black-headed-gull/1.jpg','红嘴鸥 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1429,1720,212590,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(152,46,NULL,'OFFICIAL',NULL,'/image/species/black-headed-gull/2.jpg','/image/species/black-headed-gull/2.jpg','红嘴鸥 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1024,880,49968,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(153,46,NULL,'OFFICIAL',NULL,'/image/species/black-headed-gull/3.jpg','/image/species/black-headed-gull/3.jpg','红嘴鸥 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1024,879,114119,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(154,47,NULL,'OFFICIAL',NULL,'/image/species/brown-headed-gull/1.jpg','/image/species/brown-headed-gull/1.jpg','棕头鸥 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1040,238151,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(155,47,NULL,'OFFICIAL',NULL,'/image/species/brown-headed-gull/2.jpg','/image/species/brown-headed-gull/2.jpg','棕头鸥 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1024,584,123921,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(156,47,NULL,'OFFICIAL',NULL,'/image/species/brown-headed-gull/3.jpg','/image/species/brown-headed-gull/3.jpg','棕头鸥 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1024,584,126404,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(157,48,NULL,'OFFICIAL',NULL,'/image/species/herring-gull/1.jpg','/image/species/herring-gull/1.jpg','银鸥 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,905,124921,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(158,48,NULL,'OFFICIAL',NULL,'/image/species/herring-gull/2.jpg','/image/species/herring-gull/2.jpg','银鸥 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,1055,263666,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(159,48,NULL,'OFFICIAL',NULL,'/image/species/herring-gull/3.jpg','/image/species/herring-gull/3.jpg','银鸥 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,1318,273955,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(160,49,NULL,'OFFICIAL',NULL,'/image/species/little-ringed-plover/1.jpg','/image/species/little-ringed-plover/1.jpg','金眶鸻 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,917,276136,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(161,49,NULL,'OFFICIAL',NULL,'/image/species/little-ringed-plover/2.jpg','/image/species/little-ringed-plover/2.jpg','金眶鸻 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,917,443373,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(162,49,NULL,'OFFICIAL',NULL,'/image/species/little-ringed-plover/3.jpg','/image/species/little-ringed-plover/3.jpg','金眶鸻 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,1031,527823,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(163,50,NULL,'OFFICIAL',NULL,'/image/species/kentish-plover/1.jpg','/image/species/kentish-plover/1.jpg','环颈鸻 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1121,101774,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(164,50,NULL,'OFFICIAL',NULL,'/image/species/kentish-plover/2.jpg','/image/species/kentish-plover/2.jpg','环颈鸻 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,1139,204419,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(165,50,NULL,'OFFICIAL',NULL,'/image/species/kentish-plover/3.jpg','/image/species/kentish-plover/3.jpg','环颈鸻 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,1099,129012,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(166,51,NULL,'OFFICIAL',NULL,'/image/species/common-greenshank/1.jpg','/image/species/common-greenshank/1.jpg','青脚鹬 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1032,231094,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(167,51,NULL,'OFFICIAL',NULL,'/image/species/common-greenshank/2.jpg','/image/species/common-greenshank/2.jpg','青脚鹬 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,880,187292,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(168,51,NULL,'OFFICIAL',NULL,'/image/species/common-greenshank/3.jpg','/image/species/common-greenshank/3.jpg','青脚鹬 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,1885,343616,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(169,52,NULL,'OFFICIAL',NULL,'/image/species/green-sandpiper/1.jpg','/image/species/green-sandpiper/1.jpg','白腰草鹬 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1200,1032,147392,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(170,52,NULL,'OFFICIAL',NULL,'/image/species/green-sandpiper/2.jpg','/image/species/green-sandpiper/2.jpg','白腰草鹬 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1080,696,144174,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(171,52,NULL,'OFFICIAL',NULL,'/image/species/green-sandpiper/3.jpg','/image/species/green-sandpiper/3.jpg','白腰草鹬 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,916,231329,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(172,53,NULL,'OFFICIAL',NULL,'/image/species/black-kite/1.jpg','/image/species/black-kite/1.jpg','黑鸢 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1011,92166,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(173,53,NULL,'OFFICIAL',NULL,'/image/species/black-kite/2.jpg','/image/species/black-kite/2.jpg','黑鸢 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,797,115318,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(174,53,NULL,'OFFICIAL',NULL,'/image/species/black-kite/3.jpg','/image/species/black-kite/3.jpg','黑鸢 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,1024,90358,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(175,54,NULL,'OFFICIAL',NULL,'/image/species/eurasian-sparrowhawk/1.jpg','/image/species/eurasian-sparrowhawk/1.jpg','雀鹰 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,917,264863,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(176,54,NULL,'OFFICIAL',NULL,'/image/species/eurasian-sparrowhawk/2.jpg','/image/species/eurasian-sparrowhawk/2.jpg','雀鹰 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,917,176982,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(177,54,NULL,'OFFICIAL',NULL,'/image/species/eurasian-sparrowhawk/3.jpg','/image/species/eurasian-sparrowhawk/3.jpg','雀鹰 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,917,180129,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(178,55,NULL,'OFFICIAL',NULL,'/image/species/eastern-buzzard/1.jpg','/image/species/eastern-buzzard/1.jpg','普通鵟 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,917,108322,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(179,55,NULL,'OFFICIAL',NULL,'/image/species/eastern-buzzard/2.jpg','/image/species/eastern-buzzard/2.jpg','普通鵟 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,917,85165,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(180,55,NULL,'OFFICIAL',NULL,'/image/species/eastern-buzzard/3.jpg','/image/species/eastern-buzzard/3.jpg','普通鵟 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,1031,158213,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(181,56,NULL,'OFFICIAL',NULL,'/image/species/white-tailed-eagle/1.jpg','/image/species/white-tailed-eagle/1.jpg','白尾海雕 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,917,204012,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(182,56,NULL,'OFFICIAL',NULL,'/image/species/white-tailed-eagle/2.jpg','/image/species/white-tailed-eagle/2.jpg','白尾海雕 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1200,1032,193848,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(183,56,NULL,'OFFICIAL',NULL,'/image/species/white-tailed-eagle/3.jpg','/image/species/white-tailed-eagle/3.jpg','白尾海雕 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1380,1186,145921,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(184,57,NULL,'OFFICIAL',NULL,'/image/species/common-kestrel/1.jpg','/image/species/common-kestrel/1.jpg','红隼 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,917,163422,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(185,57,NULL,'OFFICIAL',NULL,'/image/species/common-kestrel/2.jpg','/image/species/common-kestrel/2.jpg','红隼 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1175,1116,139233,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(186,57,NULL,'OFFICIAL',NULL,'/image/species/common-kestrel/3.jpg','/image/species/common-kestrel/3.jpg','红隼 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1371,860,232457,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(187,58,NULL,'OFFICIAL',NULL,'/image/species/peregrine-falcon/1.jpg','/image/species/peregrine-falcon/1.jpg','游隼 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,917,282210,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(188,58,NULL,'OFFICIAL',NULL,'/image/species/peregrine-falcon/2.jpg','/image/species/peregrine-falcon/2.jpg','游隼 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1024,880,82758,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(189,58,NULL,'OFFICIAL',NULL,'/image/species/peregrine-falcon/3.jpg','/image/species/peregrine-falcon/3.jpg','游隼 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1024,571,98376,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(190,59,NULL,'OFFICIAL',NULL,'/image/species/eurasian-hobby/1.jpg','/image/species/eurasian-hobby/1.jpg','燕隼 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,917,110104,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(191,59,NULL,'OFFICIAL',NULL,'/image/species/eurasian-hobby/2.jpg','/image/species/eurasian-hobby/2.jpg','燕隼 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1024,587,114479,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(192,59,NULL,'OFFICIAL',NULL,'/image/species/eurasian-hobby/3.jpg','/image/species/eurasian-hobby/3.jpg','燕隼 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1024,550,89516,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(193,60,NULL,'OFFICIAL',NULL,'/image/species/eurasian-eagle-owl/1.jpg','/image/species/eurasian-eagle-owl/1.jpg','雕鸮 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,774,234130,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(194,60,NULL,'OFFICIAL',NULL,'/image/species/eurasian-eagle-owl/2.jpg','/image/species/eurasian-eagle-owl/2.jpg','雕鸮 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,929,275401,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(195,60,NULL,'OFFICIAL',NULL,'/image/species/eurasian-eagle-owl/3.jpg','/image/species/eurasian-eagle-owl/3.jpg','雕鸮 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,911,302202,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(196,61,NULL,'OFFICIAL',NULL,'/image/species/long-eared-owl/1.jpg','/image/species/long-eared-owl/1.jpg','长耳鸮 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1288,1662,339285,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(197,61,NULL,'OFFICIAL',NULL,'/image/species/long-eared-owl/2.jpg','/image/species/long-eared-owl/2.jpg','长耳鸮 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1333,1720,437721,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(198,61,NULL,'OFFICIAL',NULL,'/image/species/long-eared-owl/3.jpg','/image/species/long-eared-owl/3.jpg','长耳鸮 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,2061,546184,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(199,62,NULL,'OFFICIAL',NULL,'/image/species/collared-scops-owl/1.jpg','/image/species/collared-scops-owl/1.jpg','领角鸮 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,773,301777,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(200,62,NULL,'OFFICIAL',NULL,'/image/species/collared-scops-owl/2.jpg','/image/species/collared-scops-owl/2.jpg','领角鸮 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,917,173877,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(201,62,NULL,'OFFICIAL',NULL,'/image/species/collared-scops-owl/3.jpg','/image/species/collared-scops-owl/3.jpg','领角鸮 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1350,774,148104,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(202,63,NULL,'OFFICIAL',NULL,'/image/species/spotted-dove/1.jpg','/image/species/spotted-dove/1.jpg','珠颈斑鸠 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1019,297557,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(203,63,NULL,'OFFICIAL',NULL,'/image/species/spotted-dove/2.jpg','/image/species/spotted-dove/2.jpg','珠颈斑鸠 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,1019,315431,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(204,63,NULL,'OFFICIAL',NULL,'/image/species/spotted-dove/3.jpg','/image/species/spotted-dove/3.jpg','珠颈斑鸠 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,1015,401312,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(205,64,NULL,'OFFICIAL',NULL,'/image/species/oriental-turtle-dove/1.jpg','/image/species/oriental-turtle-dove/1.jpg','山斑鸠 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1032,185065,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(206,64,NULL,'OFFICIAL',NULL,'/image/species/oriental-turtle-dove/2.jpg','/image/species/oriental-turtle-dove/2.jpg','山斑鸠 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1200,688,282961,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(207,64,NULL,'OFFICIAL',NULL,'/image/species/oriental-turtle-dove/3.jpg','/image/species/oriental-turtle-dove/3.jpg','山斑鸠 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,916,245545,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(208,65,NULL,'OFFICIAL',NULL,'/image/species/hill-pigeon/1.jpg','/image/species/hill-pigeon/1.jpg','岩鸽 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1024,587,71725,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(209,65,NULL,'OFFICIAL',NULL,'/image/species/hill-pigeon/2.jpg','/image/species/hill-pigeon/2.jpg','岩鸽 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1200,580,198473,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(210,65,NULL,'OFFICIAL',NULL,'/image/species/hill-pigeon/3.jpg','/image/species/hill-pigeon/3.jpg','岩鸽 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1024,880,92245,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(211,66,NULL,'OFFICIAL',NULL,'/image/species/common-pheasant/1.jpg','/image/species/common-pheasant/1.jpg','环颈雉 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1280,683302,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(212,66,NULL,'OFFICIAL',NULL,'/image/species/common-pheasant/2.jpg','/image/species/common-pheasant/2.jpg','环颈雉 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,1228,835120,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(213,66,NULL,'OFFICIAL',NULL,'/image/species/common-pheasant/3.jpg','/image/species/common-pheasant/3.jpg','环颈雉 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,1225,264547,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(214,67,NULL,'OFFICIAL',NULL,'/image/species/golden-pheasant/1.jpg','/image/species/golden-pheasant/1.jpg','红腹锦鸡 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,917,154173,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(215,67,NULL,'OFFICIAL',NULL,'/image/species/golden-pheasant/2.jpg','/image/species/golden-pheasant/2.jpg','红腹锦鸡 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,1004,348109,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(216,67,NULL,'OFFICIAL',NULL,'/image/species/golden-pheasant/3.jpg','/image/species/golden-pheasant/3.jpg','红腹锦鸡 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1024,587,114599,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(217,68,NULL,'OFFICIAL',NULL,'/image/species/chukar-partridge/1.jpg','/image/species/chukar-partridge/1.jpg','石鸡 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1834,233814,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(218,68,NULL,'OFFICIAL',NULL,'/image/species/chukar-partridge/2.jpg','/image/species/chukar-partridge/2.jpg','石鸡 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1500,860,152983,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(219,68,NULL,'OFFICIAL',NULL,'/image/species/chukar-partridge/3.jpg','/image/species/chukar-partridge/3.jpg','石鸡 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1000,860,116165,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(220,69,NULL,'OFFICIAL',NULL,'/image/species/common-moorhen/1.jpg','/image/species/common-moorhen/1.jpg','黑水鸡 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1155,170878,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(221,69,NULL,'OFFICIAL',NULL,'/image/species/common-moorhen/2.jpg','/image/species/common-moorhen/2.jpg','黑水鸡 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,1162,170189,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(222,69,NULL,'OFFICIAL',NULL,'/image/species/common-moorhen/3.jpg','/image/species/common-moorhen/3.jpg','黑水鸡 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,1376,292212,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(223,70,NULL,'OFFICIAL',NULL,'/image/species/eurasian-coot/1.jpg','/image/species/eurasian-coot/1.jpg','白骨顶 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1050,235298,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(224,70,NULL,'OFFICIAL',NULL,'/image/species/eurasian-coot/2.jpg','/image/species/eurasian-coot/2.jpg','白骨顶 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,1013,233832,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(225,70,NULL,'OFFICIAL',NULL,'/image/species/eurasian-coot/3.jpg','/image/species/eurasian-coot/3.jpg','白骨顶 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,916,192159,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(226,71,NULL,'OFFICIAL',NULL,'/image/species/brown-cheeked-rail/1.jpg','/image/species/brown-cheeked-rail/1.jpg','普通秧鸡 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1781,239354,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(227,71,NULL,'OFFICIAL',NULL,'/image/species/brown-cheeked-rail/2.jpg','/image/species/brown-cheeked-rail/2.jpg','普通秧鸡 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,1200,474305,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(228,71,NULL,'OFFICIAL',NULL,'/image/species/brown-cheeked-rail/3.jpg','/image/species/brown-cheeked-rail/3.jpg','普通秧鸡 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,1200,367567,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(229,72,NULL,'OFFICIAL',NULL,'/image/species/red-crowned-crane/1.jpg','/image/species/red-crowned-crane/1.jpg','丹顶鹤 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,918,212482,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(230,72,NULL,'OFFICIAL',NULL,'/image/species/red-crowned-crane/2.jpg','/image/species/red-crowned-crane/2.jpg','丹顶鹤 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,982,284421,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(231,72,NULL,'OFFICIAL',NULL,'/image/species/red-crowned-crane/3.jpg','/image/species/red-crowned-crane/3.jpg','丹顶鹤 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1024,587,115160,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(232,73,NULL,'OFFICIAL',NULL,'/image/species/common-crane/1.jpg','/image/species/common-crane/1.jpg','灰鹤 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1024,587,119525,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(233,73,NULL,'OFFICIAL',NULL,'/image/species/common-crane/2.jpg','/image/species/common-crane/2.jpg','灰鹤 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1024,587,102861,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(234,73,NULL,'OFFICIAL',NULL,'/image/species/common-crane/3.jpg','/image/species/common-crane/3.jpg','灰鹤 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1024,587,105696,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(235,74,NULL,'OFFICIAL',NULL,'/image/species/common-kingfisher/1.jpg','/image/species/common-kingfisher/1.jpg','普通翠鸟 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,947,152545,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(236,74,NULL,'OFFICIAL',NULL,'/image/species/common-kingfisher/2.jpg','/image/species/common-kingfisher/2.jpg','普通翠鸟 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,1127,234715,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(237,74,NULL,'OFFICIAL',NULL,'/image/species/common-kingfisher/3.jpg','/image/species/common-kingfisher/3.jpg','普通翠鸟 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,917,151067,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(238,75,NULL,'OFFICIAL',NULL,'/image/species/white-throated-kingfisher/1.jpg','/image/species/white-throated-kingfisher/1.jpg','白胸翡翠 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1080,1238,151247,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(239,75,NULL,'OFFICIAL',NULL,'/image/species/white-throated-kingfisher/2.jpg','/image/species/white-throated-kingfisher/2.jpg','白胸翡翠 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1024,660,94343,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(240,75,NULL,'OFFICIAL',NULL,'/image/species/white-throated-kingfisher/3.jpg','/image/species/white-throated-kingfisher/3.jpg','白胸翡翠 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,773,173619,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(241,76,NULL,'OFFICIAL',NULL,'/image/species/great-spotted-woodpecker/1.jpg','/image/species/great-spotted-woodpecker/1.jpg','大斑啄木鸟 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1109,275457,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(242,76,NULL,'OFFICIAL',NULL,'/image/species/great-spotted-woodpecker/2.jpg','/image/species/great-spotted-woodpecker/2.jpg','大斑啄木鸟 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,1131,224041,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(243,76,NULL,'OFFICIAL',NULL,'/image/species/great-spotted-woodpecker/3.jpg','/image/species/great-spotted-woodpecker/3.jpg','大斑啄木鸟 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,1020,230190,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(244,77,NULL,'OFFICIAL',NULL,'/image/species/grey-headed-woodpecker/1.jpg','/image/species/grey-headed-woodpecker/1.jpg','灰头绿啄木鸟 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,917,131194,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(245,77,NULL,'OFFICIAL',NULL,'/image/species/grey-headed-woodpecker/2.jpg','/image/species/grey-headed-woodpecker/2.jpg','灰头绿啄木鸟 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1015,660,103695,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(246,77,NULL,'OFFICIAL',NULL,'/image/species/grey-headed-woodpecker/3.jpg','/image/species/grey-headed-woodpecker/3.jpg','灰头绿啄木鸟 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1280,619,122064,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(247,78,NULL,'OFFICIAL',NULL,'/image/species/pygmy-woodpecker/1.jpg','/image/species/pygmy-woodpecker/1.jpg','星头啄木鸟 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,917,131194,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(248,78,NULL,'OFFICIAL',NULL,'/image/species/pygmy-woodpecker/2.jpg','/image/species/pygmy-woodpecker/2.jpg','星头啄木鸟 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1024,880,114564,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(249,78,NULL,'OFFICIAL',NULL,'/image/species/pygmy-woodpecker/3.jpg','/image/species/pygmy-woodpecker/3.jpg','星头啄木鸟 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1334,860,86438,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(250,79,NULL,'OFFICIAL',NULL,'/image/species/common-swift/1.jpg','/image/species/common-swift/1.jpg','普通雨燕 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1033,47915,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(251,79,NULL,'OFFICIAL',NULL,'/image/species/common-swift/2.jpg','/image/species/common-swift/2.jpg','普通雨燕 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,1032,169887,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(252,79,NULL,'OFFICIAL',NULL,'/image/species/common-swift/3.jpg','/image/species/common-swift/3.jpg','普通雨燕 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,915,119846,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(253,80,NULL,'OFFICIAL',NULL,'/image/species/pacific-swift/1.jpg','/image/species/pacific-swift/1.jpg','白腰雨燕 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1032,428062,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(254,80,NULL,'OFFICIAL',NULL,'/image/species/pacific-swift/2.jpg','/image/species/pacific-swift/2.jpg','白腰雨燕 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1100,601,71991,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(255,80,NULL,'OFFICIAL',NULL,'/image/species/pacific-swift/3.jpg','/image/species/pacific-swift/3.jpg','白腰雨燕 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,2201,299409,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(256,81,NULL,'OFFICIAL',NULL,'/image/species/common-cuckoo/1.jpg','/image/species/common-cuckoo/1.jpg','大杜鹃 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1024,587,266114,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(257,81,NULL,'OFFICIAL',NULL,'/image/species/common-cuckoo/2.jpg','/image/species/common-cuckoo/2.jpg','大杜鹃 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1406,805,222407,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(258,81,NULL,'OFFICIAL',NULL,'/image/species/common-cuckoo/3.jpg','/image/species/common-cuckoo/3.jpg','大杜鹃 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,917,297203,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(259,82,NULL,'OFFICIAL',NULL,'/image/species/indian-cuckoo/1.jpg','/image/species/indian-cuckoo/1.jpg','四声杜鹃 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1024,587,240127,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(260,82,NULL,'OFFICIAL',NULL,'/image/species/indian-cuckoo/2.jpg','/image/species/indian-cuckoo/2.jpg','四声杜鹃 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1080,1238,146165,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(261,82,NULL,'OFFICIAL',NULL,'/image/species/indian-cuckoo/3.jpg','/image/species/indian-cuckoo/3.jpg','四声杜鹃 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1099,705,87787,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(262,83,NULL,'OFFICIAL',NULL,'/image/species/asian-koel/1.jpg','/image/species/asian-koel/1.jpg','噪鹃 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,1031,242224,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(263,83,NULL,'OFFICIAL',NULL,'/image/species/asian-koel/2.jpg','/image/species/asian-koel/2.jpg','噪鹃 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1024,823,151503,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(264,83,NULL,'OFFICIAL',NULL,'/image/species/asian-koel/3.jpg','/image/species/asian-koel/3.jpg','噪鹃 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1200,688,174280,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(265,84,NULL,'OFFICIAL',NULL,'/image/species/little-grebe/1.jpg','/image/species/little-grebe/1.jpg','小䴙䴘 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,910,92826,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(266,84,NULL,'OFFICIAL',NULL,'/image/species/little-grebe/2.jpg','/image/species/little-grebe/2.jpg','小䴙䴘 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,997,280468,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(267,84,NULL,'OFFICIAL',NULL,'/image/species/little-grebe/3.jpg','/image/species/little-grebe/3.jpg','小䴙䴘 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,924,255967,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(268,85,NULL,'OFFICIAL',NULL,'/image/species/great-crested-grebe/1.jpg','/image/species/great-crested-grebe/1.jpg','凤头䴙䴘 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,916,286865,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(269,85,NULL,'OFFICIAL',NULL,'/image/species/great-crested-grebe/2.jpg','/image/species/great-crested-grebe/2.jpg','凤头䴙䴘 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,1031,363815,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(270,85,NULL,'OFFICIAL',NULL,'/image/species/great-crested-grebe/3.jpg','/image/species/great-crested-grebe/3.jpg','凤头䴙䴘 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1200,688,270337,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(271,86,NULL,'OFFICIAL',NULL,'/image/species/oriental-stork/1.jpg','/image/species/oriental-stork/1.jpg','东方白鹳 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,917,84633,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(272,86,NULL,'OFFICIAL',NULL,'/image/species/oriental-stork/2.jpg','/image/species/oriental-stork/2.jpg','东方白鹳 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,916,198754,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(273,86,NULL,'OFFICIAL',NULL,'/image/species/oriental-stork/3.jpg','/image/species/oriental-stork/3.jpg','东方白鹳 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,773,217103,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(274,87,NULL,'OFFICIAL',NULL,'/image/species/black-stork/1.jpg','/image/species/black-stork/1.jpg','黑鹳 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',1,0,1600,984,212227,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(275,87,NULL,'OFFICIAL',NULL,'/image/species/black-stork/2.jpg','/image/species/black-stork/2.jpg','黑鹳 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,1,1600,918,303974,'2026-12-05 05:31:02','2026-12-05 05:31:10'),(276,87,NULL,'OFFICIAL',NULL,'/image/species/black-stork/3.jpg','/image/species/black-stork/3.jpg','黑鹳 · 野外观察照','图鉴资料库',NULL,'','PUBLIC','APPROVED',0,2,1600,918,132382,'2026-12-05 05:31:02','2026-12-05 05:31:10');
/*!40000 ALTER TABLE `bird_photo` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `bird_species`
--

DROP TABLE IF EXISTS `bird_species`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `bird_species` (
  `id` int unsigned NOT NULL AUTO_INCREMENT,
  `family_id` int unsigned NOT NULL,
  `slug` varchar(96) COLLATE utf8mb4_unicode_ci NOT NULL,
  `common_name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `scientific_name` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `english_name` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT '',
  `genus_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT '',
  `aliases` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT '',
  `pinyin` varchar(128) COLLATE utf8mb4_unicode_ci DEFAULT '',
  `pinyin_initials` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT '',
  `description` text COLLATE utf8mb4_unicode_ci,
  `image_url` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT '',
  `common_level` varchar(16) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '鏈爣娉�',
  `residency` varchar(16) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '鏈爣娉�',
  `protection_level` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '涓夋湁鍚嶅綍',
  `representative` tinyint(1) NOT NULL DEFAULT '0',
  `enabled` tinyint(1) NOT NULL DEFAULT '1',
  `search_text` text COLLATE utf8mb4_unicode_ci,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_bird_species_slug` (`slug`),
  UNIQUE KEY `uk_bird_species_scientific` (`scientific_name`),
  KEY `idx_bird_species_family` (`family_id`),
  KEY `idx_bird_species_common_name` (`common_name`),
  CONSTRAINT `fk_bird_species_family` FOREIGN KEY (`family_id`) REFERENCES `bird_family` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=88 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `bird_species`
--

LOCK TABLES `bird_species` WRITE;
/*!40000 ALTER TABLE `bird_species` DISABLE KEYS */;
INSERT INTO `bird_species` VALUES (1,1,'magpie','喜鹊','Pica serica','','Pica','','xique','xq',NULL,'/image/species/magpie/1.jpg','常见','留鸟','三有名录',1,1,'喜鹊  Pica serica  xique xq 鸦科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(2,1,'azure-winged-magpie','灰喜鹊','Cyanopica cyanus','','Cyanopica','','','',NULL,'/image/species/azure-winged-magpie/1.jpg','常见','留鸟','三有名录',1,1,'灰喜鹊  Cyanopica cyanus    鸦科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(3,1,'large-billed-crow','大嘴乌鸦','Corvus macrorhynchos','','Corvus','','','',NULL,'/image/species/large-billed-crow/1.jpg','较常见','留鸟','三有名录',0,1,'大嘴乌鸦  Corvus macrorhynchos    鸦科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(4,2,'great-tit','大山雀','Parus minor','','Parus','','dashanque','dsq',NULL,'/image/species/great-tit/1.jpg','常见','留鸟','三有名录',1,1,'大山雀  Parus minor  dashanque dsq 山雀科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(5,2,'marsh-tit','沼泽山雀','Poecile palustris','','Poecile','','','',NULL,'/image/species/marsh-tit/1.jpg','较常见','留鸟','三有名录',0,1,'沼泽山雀  Poecile palustris    山雀科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(6,2,'yellow-bellied-tit','黄腹山雀','Pardaliparus venustulus','','Pardaliparus','','','',NULL,'/image/species/yellow-bellied-tit/1.jpg','较常见','留鸟','三有名录',0,1,'黄腹山雀  Pardaliparus venustulus    山雀科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(7,3,'barn-swallow','家燕','Hirundo rustica','','Hirundo','','','',NULL,'/image/species/barn-swallow/1.jpg','常见','夏候鸟','三有名录',1,1,'家燕  Hirundo rustica    燕科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(8,3,'red-rumped-swallow','金腰燕','Cecropis daurica','','Cecropis','','','',NULL,'/image/species/red-rumped-swallow/1.jpg','常见','夏候鸟','三有名录',0,1,'金腰燕  Cecropis daurica    燕科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(9,4,'tree-sparrow','树麻雀','Passer montanus','','Passer','','shumague','smq',NULL,'/image/species/tree-sparrow/1.jpg','常见','留鸟','三有名录',1,1,'树麻雀  Passer montanus  shumague smq 麻雀科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(10,4,'russet-sparrow','山麻雀','Passer cinnamomeus','','Passer','','','',NULL,'/image/species/russet-sparrow/1.jpg','较常见','留鸟','三有名录',0,1,'山麻雀  Passer cinnamomeus    麻雀科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(11,5,'red-tailed-water-redstart','红尾水鸲','Phoenicurus fuliginosus','','Phoenicurus','','','',NULL,'/image/species/red-tailed-water-redstart/1.jpg','常见','留鸟','三有名录',1,1,'红尾水鸲  Phoenicurus fuliginosus    鹟科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(12,5,'daurian-redstart','北红尾鸲','Phoenicurus auroreus','','Phoenicurus','','','',NULL,'/image/species/daurian-redstart/1.jpg','常见','冬候鸟','三有名录',0,1,'北红尾鸲  Phoenicurus auroreus    鹟科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(13,5,'himalayan-redstart','红胁蓝尾鸲','Tarsiger cyanurus','','Tarsiger','','','',NULL,'/image/species/himalayan-redstart/1.jpg','较常见','旅鸟','三有名录',0,1,'红胁蓝尾鸲  Tarsiger cyanurus    鹟科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(14,6,'chinese-blackbird','乌鸫','Turdus mandarinus','','Turdus','','','',NULL,'/image/species/chinese-blackbird/1.jpg','常见','留鸟','三有名录',1,1,'乌鸫  Turdus mandarinus    鸫科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(15,6,'grey-backed-thrush','灰背鸫','Turdus hortulorum','','Turdus','','','',NULL,'/image/species/grey-backed-thrush/1.jpg','较常见','冬候鸟','三有名录',0,1,'灰背鸫  Turdus hortulorum    鸫科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(16,6,'naumanns-thrush','红尾斑鸫','Turdus naumanni','','Turdus','','','',NULL,'/image/species/naumanns-thrush/1.jpg','较常见','冬候鸟','三有名录',0,1,'红尾斑鸫  Turdus naumanni    鸫科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(17,7,'white-wagtail','白鹡鸰','Motacilla alba','','Motacilla','','','',NULL,'/image/species/white-wagtail/1.jpg','常见','留鸟','三有名录',1,1,'白鹡鸰  Motacilla alba    鹡鸰科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(18,7,'eastern-yellow-wagtail','黄鹡鸰','Motacilla tschutschensis','','Motacilla','','','',NULL,'/image/species/eastern-yellow-wagtail/1.jpg','较常见','旅鸟','三有名录',0,1,'黄鹡鸰  Motacilla tschutschensis    鹡鸰科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(19,8,'long-tailed-shrike','棕背伯劳','Lanius schach','','Lanius','','','',NULL,'/image/species/long-tailed-shrike/1.jpg','常见','留鸟','三有名录',1,1,'棕背伯劳  Lanius schach    伯劳科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(20,8,'brown-shrike','红尾伯劳','Lanius cristatus','','Lanius','','','',NULL,'/image/species/brown-shrike/1.jpg','较常见','旅鸟','三有名录',0,1,'红尾伯劳  Lanius cristatus    伯劳科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(21,9,'crested-myna','八哥','Acridotheres cristatellus','','Acridotheres','','','',NULL,'/image/species/crested-myna/1.jpg','常见','留鸟','三有名录',1,1,'八哥  Acridotheres cristatellus    椋鸟科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(22,9,'red-billed-starling','丝光椋鸟','Spodiopsar sericeus','','Spodiopsar','','','',NULL,'/image/species/red-billed-starling/1.jpg','较常见','留鸟','三有名录',0,1,'丝光椋鸟  Spodiopsar sericeus    椋鸟科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(23,10,'chinese-hwamei','画眉','Garrulax canorus','','Garrulax','','','',NULL,'/image/species/chinese-hwamei/1.jpg','较常见','留鸟','国家二级',1,1,'画眉  Garrulax canorus    噪鹛科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(24,10,'white-browed-laughingthrush','白颊噪鹛','Pterorhinus sannio','','Pterorhinus','','','',NULL,'/image/species/white-browed-laughingthrush/1.jpg','较常见','留鸟','三有名录',0,1,'白颊噪鹛  Pterorhinus sannio    噪鹛科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(25,11,'silver-throated-bushtit','银喉长尾山雀','Aegithalos glaucogularis','','Aegithalos','','','',NULL,'/image/species/silver-throated-bushtit/1.jpg','常见','留鸟','三有名录',1,1,'银喉长尾山雀  Aegithalos glaucogularis    长尾山雀科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(26,12,'yellow-browed-warbler','黄腰柳莺','Phylloscopus proregulus','','Phylloscopus','','','',NULL,'/image/species/yellow-browed-warbler/1.jpg','常见','旅鸟','三有名录',1,1,'黄腰柳莺  Phylloscopus proregulus    柳莺科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(27,12,'dusky-warbler','褐柳莺','Phylloscopus fuscatus','','Phylloscopus','','','',NULL,'/image/species/dusky-warbler/1.jpg','较常见','旅鸟','三有名录',0,1,'褐柳莺  Phylloscopus fuscatus    柳莺科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(28,13,'oriental-greenfinch','金翅雀','Chloris sinica','','Chloris','','','',NULL,'/image/species/oriental-greenfinch/1.jpg','常见','留鸟','三有名录',1,1,'金翅雀  Chloris sinica    燕雀科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(29,13,'brambling','燕雀','Fringilla montifringilla','','Fringilla','','','',NULL,'/image/species/brambling/1.jpg','较常见','冬候鸟','三有名录',0,1,'燕雀  Fringilla montifringilla    燕雀科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(30,14,'black-faced-bunting','灰头鹀','Emberiza spodocephala','','Emberiza','','','',NULL,'/image/species/black-faced-bunting/1.jpg','较常见','旅鸟','三有名录',1,1,'灰头鹀  Emberiza spodocephala    鹀科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(31,14,'tristrams-bunting','白眉鹀','Emberiza tristrami','','Emberiza','','','',NULL,'/image/species/tristrams-bunting/1.jpg','较常见','旅鸟','三有名录',0,1,'白眉鹀  Emberiza tristrami    鹀科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(32,15,'light-vented-bulbul','白头鹎','Pycnonotus sinensis','','Pycnonotus','','baitoubei','btb',NULL,'/image/species/light-vented-bulbul/1.jpg','常见','留鸟','三有名录',1,1,'白头鹎  Pycnonotus sinensis  baitoubei btb 鹎科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(33,15,'red-whiskered-bulbul','红耳鹎','Pycnonotus jocosus','','Pycnonotus','','','',NULL,'/image/species/red-whiskered-bulbul/1.jpg','较常见','留鸟','三有名录',0,1,'红耳鹎  Pycnonotus jocosus    鹎科 雀形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(34,16,'mallard','绿头鸭','Anas platyrhynchos','','Anas','','lvtouya','lty',NULL,'/image/species/mallard/1.jpg','常见','冬候鸟','三有名录',1,1,'绿头鸭  Anas platyrhynchos  lvtouya lty 鸭科 雁形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(35,16,'eastern-spot-billed-duck','斑嘴鸭','Anas zonorhyncha','','Anas','','','',NULL,'/image/species/eastern-spot-billed-duck/1.jpg','常见','留鸟','三有名录',0,1,'斑嘴鸭  Anas zonorhyncha    鸭科 雁形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(36,16,'mandarin-duck','鸳鸯','Aix galericulata','','Aix','','','',NULL,'/image/species/mandarin-duck/1.jpg','较常见','留鸟','国家二级',1,1,'鸳鸯  Aix galericulata    鸭科 雁形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(37,16,'swan-goose','鸿雁','Anser cygnoides','','Anser','','','',NULL,'/image/species/swan-goose/1.jpg','较常见','冬候鸟','国家二级',0,1,'鸿雁  Anser cygnoides    鸭科 雁形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(38,16,'ruddy-shelduck','赤麻鸭','Tadorna ferruginea','','Tadorna','','','',NULL,'/image/species/ruddy-shelduck/1.jpg','常见','冬候鸟','三有名录',0,1,'赤麻鸭  Tadorna ferruginea    鸭科 雁形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(39,17,'night-heron','夜鹭','Nycticorax nycticorax','','Nycticorax','','yelu','yl',NULL,'/image/species/night-heron/1.jpg','常见','留鸟','三有名录',1,1,'夜鹭  Nycticorax nycticorax  yelu yl 鹭科 鹈形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(40,17,'grey-heron','苍鹭','Ardea cinerea','','Ardea','','','',NULL,'/image/species/grey-heron/1.jpg','常见','留鸟','三有名录',1,1,'苍鹭  Ardea cinerea    鹭科 鹈形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(41,17,'little-egret','白鹭','Egretta garzetta','','Egretta','','','',NULL,'/image/species/little-egret/1.jpg','常见','留鸟','三有名录',1,1,'白鹭  Egretta garzetta    鹭科 鹈形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(42,17,'chinese-pond-heron','池鹭','Ardeola bacchus','','Ardeola','','','',NULL,'/image/species/chinese-pond-heron/1.jpg','常见','夏候鸟','三有名录',0,1,'池鹭  Ardeola bacchus    鹭科 鹈形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(43,17,'cattle-egret','牛背鹭','Bubulcus ibis','','Bubulcus','','','',NULL,'/image/species/cattle-egret/1.jpg','较常见','夏候鸟','三有名录',0,1,'牛背鹭  Bubulcus ibis    鹭科 鹈形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(44,18,'crested-ibis','朱鹮','Nipponia nippon','','Nipponia','','','',NULL,'/image/species/crested-ibis/1.jpg','少见','留鸟','国家一级',1,1,'朱鹮  Nipponia nippon    鹮科 鹈形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(45,18,'eurasian-spoonbill','白琵鹭','Platalea leucorodia','','Platalea','','','',NULL,'/image/species/eurasian-spoonbill/1.jpg','较常见','冬候鸟','国家二级',0,1,'白琵鹭  Platalea leucorodia    鹮科 鹈形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(46,19,'black-headed-gull','红嘴鸥','Chroicocephalus ridibundus','','Chroicocephalus','','hongzuio','hzo',NULL,'/image/species/black-headed-gull/1.jpg','常见','冬候鸟','三有名录',1,1,'红嘴鸥  Chroicocephalus ridibundus  hongzuio hzo 鸥科 鸻形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(47,19,'brown-headed-gull','棕头鸥','Chroicocephalus brunnicephalus','','Chroicocephalus','','','',NULL,'/image/species/brown-headed-gull/1.jpg','较常见','冬候鸟','三有名录',0,1,'棕头鸥  Chroicocephalus brunnicephalus    鸥科 鸻形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(48,19,'herring-gull','银鸥','Larus argentatus','','Larus','','','',NULL,'/image/species/herring-gull/1.jpg','较常见','冬候鸟','三有名录',0,1,'银鸥  Larus argentatus    鸥科 鸻形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(49,20,'little-ringed-plover','金眶鸻','Charadrius dubius','','Charadrius','','','',NULL,'/image/species/little-ringed-plover/1.jpg','常见','夏候鸟','三有名录',1,1,'金眶鸻  Charadrius dubius    鸻科 鸻形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(50,20,'kentish-plover','环颈鸻','Charadrius alexandrinus','','Charadrius','','','',NULL,'/image/species/kentish-plover/1.jpg','较常见','留鸟','三有名录',0,1,'环颈鸻  Charadrius alexandrinus    鸻科 鸻形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(51,21,'common-greenshank','青脚鹬','Tringa nebularia','','Tringa','','','',NULL,'/image/species/common-greenshank/1.jpg','较常见','旅鸟','三有名录',1,1,'青脚鹬  Tringa nebularia    鹬科 鸻形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(52,21,'green-sandpiper','白腰草鹬','Tringa ochropus','','Tringa','','','',NULL,'/image/species/green-sandpiper/1.jpg','较常见','冬候鸟','三有名录',0,1,'白腰草鹬  Tringa ochropus    鹬科 鸻形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(53,22,'black-kite','黑鸢','Milvus migrans','','Milvus','','','',NULL,'/image/species/black-kite/1.jpg','较常见','留鸟','国家二级',1,1,'黑鸢  Milvus migrans    鹰科 鹰形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(54,22,'eurasian-sparrowhawk','雀鹰','Accipiter nisus','','Accipiter','','','',NULL,'/image/species/eurasian-sparrowhawk/1.jpg','较常见','冬候鸟','国家二级',0,1,'雀鹰  Accipiter nisus    鹰科 鹰形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(55,22,'eastern-buzzard','普通鵟','Buteo japonicus','','Buteo','','','',NULL,'/image/species/eastern-buzzard/1.jpg','较常见','冬候鸟','国家二级',0,1,'普通鵟  Buteo japonicus    鹰科 鹰形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(56,22,'white-tailed-eagle','白尾海雕','Haliaeetus albicilla','','Haliaeetus','','','',NULL,'/image/species/white-tailed-eagle/1.jpg','罕见','冬候鸟','国家一级',1,1,'白尾海雕  Haliaeetus albicilla    鹰科 鹰形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(57,23,'common-kestrel','红隼','Falco tinnunculus','','Falco','','hongsun','hs',NULL,'/image/species/common-kestrel/1.jpg','常见','留鸟','国家二级',1,1,'红隼  Falco tinnunculus  hongsun hs 隼科 隼形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(58,23,'peregrine-falcon','游隼','Falco peregrinus','','Falco','','','',NULL,'/image/species/peregrine-falcon/1.jpg','较常见','留鸟','国家二级',1,1,'游隼  Falco peregrinus    隼科 隼形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(59,23,'eurasian-hobby','燕隼','Falco subbuteo','','Falco','','','',NULL,'/image/species/eurasian-hobby/1.jpg','较常见','夏候鸟','国家二级',0,1,'燕隼  Falco subbuteo    隼科 隼形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(60,24,'eurasian-eagle-owl','雕鸮','Bubo bubo','','Bubo','','','',NULL,'/image/species/eurasian-eagle-owl/1.jpg','较常见','留鸟','国家二级',1,1,'雕鸮  Bubo bubo    鸱鸮科 鸮形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(61,24,'long-eared-owl','长耳鸮','Asio otus','','Asio','','','',NULL,'/image/species/long-eared-owl/1.jpg','较常见','冬候鸟','国家二级',1,1,'长耳鸮  Asio otus    鸱鸮科 鸮形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(62,24,'collared-scops-owl','领角鸮','Otus lettia','','Otus','','','',NULL,'/image/species/collared-scops-owl/1.jpg','较常见','留鸟','国家二级',0,1,'领角鸮  Otus lettia    鸱鸮科 鸮形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(63,25,'spotted-dove','珠颈斑鸠','Spilopelia chinensis','','Spilopelia','','','',NULL,'/image/species/spotted-dove/1.jpg','常见','留鸟','三有名录',1,1,'珠颈斑鸠  Spilopelia chinensis    鸠鸽科 鸽形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(64,25,'oriental-turtle-dove','山斑鸠','Streptopelia orientalis','','Streptopelia','','','',NULL,'/image/species/oriental-turtle-dove/1.jpg','常见','留鸟','三有名录',1,1,'山斑鸠  Streptopelia orientalis    鸠鸽科 鸽形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(65,25,'hill-pigeon','岩鸽','Columba rupestris','','Columba','','','',NULL,'/image/species/hill-pigeon/1.jpg','较常见','留鸟','三有名录',0,1,'岩鸽  Columba rupestris    鸠鸽科 鸽形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(66,26,'common-pheasant','环颈雉','Phasianus colchicus','','Phasianus','','','',NULL,'/image/species/common-pheasant/1.jpg','常见','留鸟','三有名录',1,1,'环颈雉  Phasianus colchicus    雉科 鸡形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(67,26,'golden-pheasant','红腹锦鸡','Chrysolophus pictus','','Chrysolophus','','','',NULL,'/image/species/golden-pheasant/1.jpg','较常见','留鸟','国家二级',1,1,'红腹锦鸡  Chrysolophus pictus    雉科 鸡形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(68,26,'chukar-partridge','石鸡','Alectoris chukar','','Alectoris','','','',NULL,'/image/species/chukar-partridge/1.jpg','较常见','留鸟','三有名录',0,1,'石鸡  Alectoris chukar    雉科 鸡形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(69,27,'common-moorhen','黑水鸡','Gallinula chloropus','','Gallinula','','','',NULL,'/image/species/common-moorhen/1.jpg','常见','留鸟','三有名录',1,1,'黑水鸡  Gallinula chloropus    秧鸡科 鹤形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(70,27,'eurasian-coot','白骨顶','Fulica atra','','Fulica','','','',NULL,'/image/species/eurasian-coot/1.jpg','常见','冬候鸟','三有名录',1,1,'白骨顶  Fulica atra    秧鸡科 鹤形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(71,27,'brown-cheeked-rail','普通秧鸡','Rallus indicus','','Rallus','','','',NULL,'/image/species/brown-cheeked-rail/1.jpg','较常见','旅鸟','三有名录',0,1,'普通秧鸡  Rallus indicus    秧鸡科 鹤形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(72,28,'red-crowned-crane','丹顶鹤','Grus japonensis','','Grus','','','',NULL,'/image/species/red-crowned-crane/1.jpg','少见','冬候鸟','国家一级',1,1,'丹顶鹤  Grus japonensis    鹤科 鹤形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(73,28,'common-crane','灰鹤','Grus grus','','Grus','','','',NULL,'/image/species/common-crane/1.jpg','较常见','冬候鸟','国家二级',1,1,'灰鹤  Grus grus    鹤科 鹤形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(74,29,'common-kingfisher','普通翠鸟','Alcedo atthis','','Alcedo','','','',NULL,'/image/species/common-kingfisher/1.jpg','较常见','留鸟','三有名录',1,1,'普通翠鸟  Alcedo atthis    翠鸟科 佛法僧目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(75,29,'white-throated-kingfisher','白胸翡翠','Halcyon smyrnensis','','Halcyon','','','',NULL,'/image/species/white-throated-kingfisher/1.jpg','较常见','留鸟','国家二级',0,1,'白胸翡翠  Halcyon smyrnensis    翠鸟科 佛法僧目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(76,30,'great-spotted-woodpecker','大斑啄木鸟','Dendrocopos major','','Dendrocopos','','','',NULL,'/image/species/great-spotted-woodpecker/1.jpg','常见','留鸟','三有名录',1,1,'大斑啄木鸟  Dendrocopos major    啄木鸟科 啄木鸟目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(77,30,'grey-headed-woodpecker','灰头绿啄木鸟','Picus canus','','Picus','','','',NULL,'/image/species/grey-headed-woodpecker/1.jpg','较常见','留鸟','三有名录',0,1,'灰头绿啄木鸟  Picus canus    啄木鸟科 啄木鸟目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(78,30,'pygmy-woodpecker','星头啄木鸟','Yungipicus canicapillus','','Yungipicus','','','',NULL,'/image/species/pygmy-woodpecker/1.jpg','较常见','留鸟','三有名录',0,1,'星头啄木鸟  Yungipicus canicapillus    啄木鸟科 啄木鸟目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(79,31,'common-swift','普通雨燕','Apus apus','','Apus','','','',NULL,'/image/species/common-swift/1.jpg','常见','夏候鸟','三有名录',1,1,'普通雨燕  Apus apus    雨燕科 雨燕目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(80,31,'pacific-swift','白腰雨燕','Apus pacificus','','Apus','','','',NULL,'/image/species/pacific-swift/1.jpg','常见','夏候鸟','三有名录',0,1,'白腰雨燕  Apus pacificus    雨燕科 雨燕目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(81,32,'common-cuckoo','大杜鹃','Cuculus canorus','','Cuculus','','','',NULL,'/image/species/common-cuckoo/1.jpg','常见','夏候鸟','三有名录',1,1,'大杜鹃  Cuculus canorus    杜鹃科 鹃形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(82,32,'indian-cuckoo','四声杜鹃','Cuculus micropterus','','Cuculus','','','',NULL,'/image/species/indian-cuckoo/1.jpg','较常见','夏候鸟','三有名录',0,1,'四声杜鹃  Cuculus micropterus    杜鹃科 鹃形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(83,32,'asian-koel','噪鹃','Eudynamys scolopaceus','','Eudynamys','','','',NULL,'/image/species/asian-koel/1.jpg','较常见','夏候鸟','三有名录',0,1,'噪鹃  Eudynamys scolopaceus    杜鹃科 鹃形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(84,33,'little-grebe','小䴙䴘','Tachybaptus ruficollis','','Tachybaptus','','','',NULL,'/image/species/little-grebe/1.jpg','常见','留鸟','三有名录',1,1,'小䴙䴘  Tachybaptus ruficollis    䴙䴘科 䴙䴘目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(85,33,'great-crested-grebe','凤头䴙䴘','Podiceps cristatus','','Podiceps','','','',NULL,'/image/species/great-crested-grebe/1.jpg','较常见','冬候鸟','三有名录',0,1,'凤头䴙䴘  Podiceps cristatus    䴙䴘科 䴙䴘目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(86,34,'oriental-stork','东方白鹳','Ciconia boyciana','','Ciconia','','','',NULL,'/image/species/oriental-stork/1.jpg','少见','冬候鸟','国家一级',1,1,'东方白鹳  Ciconia boyciana    鹳科 鹳形目','2026-12-05 05:10:13','2026-12-05 05:31:02'),(87,34,'black-stork','黑鹳','Ciconia nigra','','Ciconia','','','',NULL,'/image/species/black-stork/1.jpg','少见','冬候鸟','国家一级',1,1,'黑鹳  Ciconia nigra    鹳科 鹳形目','2026-12-05 05:10:13','2026-12-05 05:31:02');
/*!40000 ALTER TABLE `bird_species` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `bird_species_habitat`
--

DROP TABLE IF EXISTS `bird_species_habitat`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `bird_species_habitat` (
  `species_id` int unsigned NOT NULL,
  `habitat_id` int unsigned NOT NULL,
  PRIMARY KEY (`species_id`,`habitat_id`),
  KEY `idx_bird_species_habitat_habitat` (`habitat_id`),
  CONSTRAINT `fk_bird_species_habitat_habitat` FOREIGN KEY (`habitat_id`) REFERENCES `bird_habitat` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_bird_species_habitat_species` FOREIGN KEY (`species_id`) REFERENCES `bird_species` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `bird_species_habitat`
--

LOCK TABLES `bird_species_habitat` WRITE;
/*!40000 ALTER TABLE `bird_species_habitat` DISABLE KEYS */;
INSERT INTO `bird_species_habitat` VALUES (34,1),(35,1),(36,1),(37,1),(38,1),(39,1),(40,1),(41,1),(42,1),(43,1),(44,1),(45,1),(46,1),(47,1),(48,1),(49,1),(50,1),(51,1),(52,1),(69,1),(70,1),(71,1),(72,1),(73,1),(84,1),(85,1),(86,1),(87,1),(34,2),(35,2),(36,2),(37,2),(38,2),(39,2),(40,2),(41,2),(42,2),(43,2),(44,2),(45,2),(46,2),(47,2),(48,2),(49,2),(50,2),(51,2),(52,2),(69,2),(70,2),(71,2),(72,2),(73,2),(74,2),(75,2),(84,2),(85,2),(86,2),(87,2),(1,3),(2,3),(3,3),(4,3),(5,3),(6,3),(7,3),(8,3),(9,3),(10,3),(11,3),(12,3),(13,3),(14,3),(15,3),(16,3),(17,3),(18,3),(19,3),(20,3),(21,3),(22,3),(23,3),(24,3),(25,3),(26,3),(27,3),(28,3),(29,3),(30,3),(31,3),(32,3),(33,3),(53,3),(54,3),(55,3),(56,3),(57,3),(58,3),(59,3),(60,3),(61,3),(62,3),(63,3),(64,3),(65,3),(66,3),(67,3),(68,3),(74,3),(75,3),(76,3),(77,3),(78,3),(81,3),(82,3),(83,3),(1,4),(2,4),(3,4),(4,4),(5,4),(6,4),(7,4),(8,4),(9,4),(10,4),(11,4),(12,4),(13,4),(14,4),(15,4),(16,4),(17,4),(18,4),(19,4),(20,4),(21,4),(22,4),(23,4),(24,4),(25,4),(26,4),(27,4),(28,4),(29,4),(30,4),(31,4),(32,4),(33,4),(63,4),(64,4),(65,4),(79,4),(80,4),(9,5),(10,5),(63,5),(64,5),(65,5),(66,5),(67,5),(68,5),(81,5),(82,5),(83,5),(53,6),(54,6),(55,6),(56,6),(57,6),(58,6),(59,6),(53,7),(54,7),(55,7),(56,7),(57,7),(58,7),(59,7),(60,7),(61,7),(62,7),(66,7),(67,7),(68,7),(76,7),(77,7),(78,7),(79,7),(80,7),(46,8),(47,8),(48,8),(49,8),(50,8),(51,8),(52,8);
/*!40000 ALTER TABLE `bird_species_habitat` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `birding_sessions`
--

DROP TABLE IF EXISTS `birding_sessions`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `birding_sessions` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `user_id` int unsigned NOT NULL,
  `started_at` date NOT NULL,
  `location` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `weather` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `notes` varchar(500) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_birding_sessions_user_time` (`user_id`,`started_at`),
  CONSTRAINT `fk_birding_sessions_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `birding_sessions`
--

LOCK TABLES `birding_sessions` WRITE;
/*!40000 ALTER TABLE `birding_sessions` DISABLE KEYS */;
/*!40000 ALTER TABLE `birding_sessions` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `checkins`
--

DROP TABLE IF EXISTS `checkins`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `checkins` (
  `id` int unsigned NOT NULL AUTO_INCREMENT,
  `user_id` int unsigned NOT NULL,
  `bird_name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_checkin` (`user_id`,`bird_name`),
  CONSTRAINT `checkins_ibfk_1` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=20 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `checkins`
--

LOCK TABLES `checkins` WRITE;
/*!40000 ALTER TABLE `checkins` DISABLE KEYS */;
INSERT INTO `checkins` VALUES (1,1,'麻雀属','2026-07-05 13:37:37'),(3,1,'啄木鸟属','2026-07-05 13:39:43'),(4,1,'鸱鸮科','2026-07-05 13:47:17'),(5,1,'松鸡属','2026-07-05 13:47:21'),(6,1,'山雀属','2026-07-05 13:47:26'),(7,1,'鹰属','2026-07-05 13:47:32'),(8,1,'夜鹭亚科','2026-07-05 13:47:49'),(9,1,'鸭科','2026-07-05 13:47:55'),(10,1,'鹮科','2026-07-05 13:48:02'),(11,1,'雪鸡属','2026-07-05 13:48:14'),(12,2,'夜鹭亚科','2026-07-05 14:30:23'),(17,9,'啄木鸟属','2026-11-09 02:18:01'),(18,9,'夜鹭亚科','2026-11-09 02:18:33'),(19,9,'鸱鸮科','2026-11-09 02:31:08');
/*!40000 ALTER TABLE `checkins` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `comments`
--

DROP TABLE IF EXISTS `comments`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `comments` (
  `id` int unsigned NOT NULL AUTO_INCREMENT,
  `user_id` int unsigned NOT NULL,
  `bird_name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `content` text COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `user_id` (`user_id`),
  CONSTRAINT `comments_ibfk_1` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=16 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `comments`
--

LOCK TABLES `comments` WRITE;
/*!40000 ALTER TABLE `comments` DISABLE KEYS */;
INSERT INTO `comments` VALUES (1,1,'啄木鸟属','111','2026-07-05 13:32:01'),(2,1,'夜鹭亚科','夜师傅真好看','2026-07-05 14:29:02'),(3,2,'夜鹭亚科','傻福夜鹭','2026-07-05 14:30:16'),(4,2,'鸱鸮科','雕枭可爱捏','2026-07-05 14:33:51'),(5,2,'鸫属','我不小心惹到了乌鸫，现在我家已经被乌鸫标记了，现在一出门全是天降大粪😄','2026-07-05 14:35:03'),(6,2,'斑鸠属','咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕咕😡咕咕','2026-07-05 14:38:42'),(7,2,'斑鸠属','咕咕咕，咕咕故？','2026-07-05 14:38:50'),(8,3,'夜鹭亚科','那我缺的洗手液这一块的谁给我补啊','2026-07-05 14:42:11'),(9,3,'斑鸠属','咕咕最好的朋友隼师傅怎么没来？','2026-07-05 14:43:11'),(10,4,'夜鹭亚科','🪨🪨🪨🪨🪨🪨🪨🪨🪨🪨','2026-07-05 14:49:00'),(11,1,'隼属','隼师傅的好朋友傻咕咕呢？','2026-07-05 14:50:38'),(12,2,'隼属','隼师傅：好朋友，好吃😋','2026-07-05 14:51:06');
/*!40000 ALTER TABLE `comments` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `diary`
--

DROP TABLE IF EXISTS `diary`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `diary` (
  `id` int unsigned NOT NULL AUTO_INCREMENT,
  `user_id` int unsigned NOT NULL,
  `title` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `content` text COLLATE utf8mb4_unicode_ci,
  `location` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT '',
  `bird_name` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT '',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `user_id` (`user_id`),
  CONSTRAINT `diary_ibfk_1` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `diary`
--

LOCK TABLES `diary` WRITE;
/*!40000 ALTER TABLE `diary` DISABLE KEYS */;
/*!40000 ALTER TABLE `diary` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `favorites`
--

DROP TABLE IF EXISTS `favorites`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `favorites` (
  `id` int unsigned NOT NULL AUTO_INCREMENT,
  `user_id` int unsigned NOT NULL,
  `bird_name` varchar(64) COLLATE utf8mb4_unicode_ci NOT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_fav` (`user_id`,`bird_name`),
  CONSTRAINT `favorites_ibfk_1` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=9 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `favorites`
--

LOCK TABLES `favorites` WRITE;
/*!40000 ALTER TABLE `favorites` DISABLE KEYS */;
INSERT INTO `favorites` VALUES (1,1,'啄木鸟属','2026-07-05 13:32:03'),(2,1,'斑鸠属','2026-07-08 00:35:39'),(6,9,'啄木鸟属','2026-11-09 02:18:00'),(7,9,'夜鹭亚科','2026-11-09 02:18:32'),(8,9,'鸱鸮科','2026-11-09 02:31:10');
/*!40000 ALTER TABLE `favorites` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sessions`
--

DROP TABLE IF EXISTS `sessions`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sessions` (
  `session_id` varchar(128) COLLATE utf8mb4_unicode_ci NOT NULL,
  `expires` int unsigned NOT NULL,
  `data` mediumtext COLLATE utf8mb4_unicode_ci,
  PRIMARY KEY (`session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sessions`
--

LOCK TABLES `sessions` WRITE;
/*!40000 ALTER TABLE `sessions` DISABLE KEYS */;
/*!40000 ALTER TABLE `sessions` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_auth_audit_log`
--

DROP TABLE IF EXISTS `sys_auth_audit_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_auth_audit_log` (
  `id` bigint unsigned NOT NULL AUTO_INCREMENT,
  `operator_id` int unsigned DEFAULT NULL,
  `operator_name` varchar(100) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `target_type` varchar(30) COLLATE utf8mb4_unicode_ci NOT NULL,
  `target_id` int unsigned DEFAULT NULL,
  `action` varchar(60) COLLATE utf8mb4_unicode_ci NOT NULL,
  `before_value` text COLLATE utf8mb4_unicode_ci,
  `after_value` text COLLATE utf8mb4_unicode_ci,
  `client_ip` varchar(64) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_auth_audit_target` (`target_type`,`target_id`),
  KEY `idx_created_at` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_auth_audit_log`
--

LOCK TABLES `sys_auth_audit_log` WRITE;
/*!40000 ALTER TABLE `sys_auth_audit_log` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_auth_audit_log` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_department`
--

DROP TABLE IF EXISTS `sys_department`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_department` (
  `id` int unsigned NOT NULL AUTO_INCREMENT,
  `parent_id` int unsigned DEFAULT NULL,
  `code` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `leader_user_id` int unsigned DEFAULT NULL,
  `status` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ACTIVE',
  `is_default` tinyint(1) NOT NULL DEFAULT '0',
  `sort_order` int NOT NULL DEFAULT '0',
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_department_code` (`code`),
  KEY `idx_department_parent` (`parent_id`),
  KEY `fk_department_leader` (`leader_user_id`),
  CONSTRAINT `fk_department_leader` FOREIGN KEY (`leader_user_id`) REFERENCES `users` (`id`) ON DELETE SET NULL,
  CONSTRAINT `fk_department_parent` FOREIGN KEY (`parent_id`) REFERENCES `sys_department` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_department`
--

LOCK TABLES `sys_department` WRITE;
/*!40000 ALTER TABLE `sys_department` DISABLE KEYS */;
INSERT INTO `sys_department` VALUES (1,NULL,'BIRDWATCHERS','观鸟社区',NULL,'ACTIVE',1,10,'2026-12-05 05:10:13','2026-12-05 05:10:13');
/*!40000 ALTER TABLE `sys_department` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_permission`
--

DROP TABLE IF EXISTS `sys_permission`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_permission` (
  `id` int unsigned NOT NULL AUTO_INCREMENT,
  `code` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `module` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `description` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT '',
  `sort_order` int NOT NULL DEFAULT '0',
  `built_in` tinyint(1) NOT NULL DEFAULT '0',
  `status` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ACTIVE',
  `risk_level` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'LOW',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_permission_code` (`code`)
) ENGINE=InnoDB AUTO_INCREMENT=17 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_permission`
--

LOCK TABLES `sys_permission` WRITE;
/*!40000 ALTER TABLE `sys_permission` DISABLE KEYS */;
INSERT INTO `sys_permission` VALUES (1,'user.profile.read','查看个人档案','用户中心','查看当前用户的个人资料',10,1,'ACTIVE','LOW','2026-12-05 05:10:13'),(2,'user.profile.update','修改个人资料','用户中心','修改公开昵称和个人简介',20,1,'ACTIVE','LOW','2026-12-05 05:10:13'),(3,'user.password.update','修改密码','用户中心','修改当前账号密码',30,1,'ACTIVE','LOW','2026-12-05 05:10:13'),(4,'social.checkin.read','查看观察记录','观鸟记录','查看自己的鸟类观察记录',40,1,'ACTIVE','LOW','2026-12-05 05:10:13'),(5,'social.checkin','管理观察记录','观鸟记录','保存或删除鸟类观察记录',50,1,'ACTIVE','LOW','2026-12-05 05:10:13'),(6,'social.favorite.read','查看收藏','观鸟记录','查看自己的收藏物种',60,1,'ACTIVE','LOW','2026-12-05 05:10:13'),(7,'social.favorite','管理收藏','观鸟记录','收藏或取消收藏鸟类',70,1,'ACTIVE','LOW','2026-12-05 05:10:13'),(8,'social.comment.create','发布观察评论','社区互动','在鸟类详情页发布评论',80,1,'ACTIVE','LOW','2026-12-05 05:10:13'),(9,'social.diary.create','发布观鸟日记','社区互动','发布公开观鸟日记',90,1,'ACTIVE','LOW','2026-12-05 05:10:13'),(10,'social.achievements.read','查看成就','社区互动','查看个人成就徽章',100,1,'ACTIVE','LOW','2026-12-05 05:10:13'),(11,'ai.identify','使用 AI 鸟类识别','智能识别','上传图片识别鸟类候选',105,1,'ACTIVE','LOW','2026-12-05 05:10:13'),(12,'ai.chat','使用鸟类知识问答','智能识别','询问鸟类知识并继续上下文对话',106,1,'ACTIVE','LOW','2026-12-05 05:10:13'),(13,'bird.catalog.manage','管理鸟类图鉴','数据管理','审核物种图片和模型映射',107,1,'ACTIVE','MEDIUM','2026-12-05 05:10:13'),(14,'admin.console.access','进入管理后台','系统管理','校验管理员后台访问权限',110,1,'ACTIVE','MEDIUM','2026-12-05 05:10:13'),(15,'admin.user.read','查看用户授权','权限管理','查看用户及其角色',120,1,'ACTIVE','LOW','2026-12-05 05:10:13'),(16,'admin.rbac.manage','管理角色权限','权限管理','分配用户角色和角色权限',130,1,'ACTIVE','HIGH','2026-12-05 05:10:13');
/*!40000 ALTER TABLE `sys_permission` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_permission_dependency`
--

DROP TABLE IF EXISTS `sys_permission_dependency`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_permission_dependency` (
  `permission_id` int unsigned NOT NULL,
  `required_permission_id` int unsigned NOT NULL,
  PRIMARY KEY (`permission_id`,`required_permission_id`),
  KEY `fk_permission_dependency_required` (`required_permission_id`),
  CONSTRAINT `fk_permission_dependency_permission` FOREIGN KEY (`permission_id`) REFERENCES `sys_permission` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_permission_dependency_required` FOREIGN KEY (`required_permission_id`) REFERENCES `sys_permission` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_permission_dependency`
--

LOCK TABLES `sys_permission_dependency` WRITE;
/*!40000 ALTER TABLE `sys_permission_dependency` DISABLE KEYS */;
INSERT INTO `sys_permission_dependency` VALUES (2,1),(3,1),(5,4),(7,6),(13,14),(16,14);
/*!40000 ALTER TABLE `sys_permission_dependency` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_permission_package`
--

DROP TABLE IF EXISTS `sys_permission_package`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_permission_package` (
  `id` int unsigned NOT NULL AUTO_INCREMENT,
  `code` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `description` varchar(500) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT '',
  `status` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ACTIVE',
  `sort_order` int NOT NULL DEFAULT '0',
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_permission_package_code` (`code`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_permission_package`
--

LOCK TABLES `sys_permission_package` WRITE;
/*!40000 ALTER TABLE `sys_permission_package` DISABLE KEYS */;
INSERT INTO `sys_permission_package` VALUES (1,'USER_BASIC','用户基础包','个人资料、观察和收藏的基础权限','ACTIVE',10,'2026-12-05 05:10:13','2026-12-05 05:10:13'),(2,'FIELD_OBSERVER','野外观察包','观察记录、收藏、评论和日记权限','ACTIVE',20,'2026-12-05 05:10:13','2026-12-05 05:10:13'),(3,'AI_IDENTIFIER','AI 识别包','拍照识别和人工确认权限','ACTIVE',30,'2026-12-05 05:10:13','2026-12-05 05:10:13'),(4,'CATALOG_REVIEWER','物种审核包','后台入口和物种资料维护权限','ACTIVE',40,'2026-12-05 05:10:13','2026-12-05 05:10:13'),(5,'RBAC_MANAGER','权限管理包','后台入口和角色权限维护权限','ACTIVE',50,'2026-12-05 05:10:13','2026-12-05 05:10:13');
/*!40000 ALTER TABLE `sys_permission_package` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_permission_package_item`
--

DROP TABLE IF EXISTS `sys_permission_package_item`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_permission_package_item` (
  `package_id` int unsigned NOT NULL,
  `permission_id` int unsigned NOT NULL,
  PRIMARY KEY (`package_id`,`permission_id`),
  KEY `fk_package_item_permission` (`permission_id`),
  CONSTRAINT `fk_package_item_package` FOREIGN KEY (`package_id`) REFERENCES `sys_permission_package` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_package_item_permission` FOREIGN KEY (`permission_id`) REFERENCES `sys_permission` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_permission_package_item`
--

LOCK TABLES `sys_permission_package_item` WRITE;
/*!40000 ALTER TABLE `sys_permission_package_item` DISABLE KEYS */;
INSERT INTO `sys_permission_package_item` VALUES (1,1),(1,2),(1,3),(2,4),(2,5),(2,6),(2,7),(2,8),(2,9),(2,10),(3,11),(3,12),(4,13),(4,14),(5,14),(5,16);
/*!40000 ALTER TABLE `sys_permission_package_item` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_role`
--

DROP TABLE IF EXISTS `sys_role`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_role` (
  `id` int unsigned NOT NULL AUTO_INCREMENT,
  `code` varchar(50) COLLATE utf8mb4_unicode_ci NOT NULL,
  `name` varchar(100) COLLATE utf8mb4_unicode_ci NOT NULL,
  `description` varchar(500) COLLATE utf8mb4_unicode_ci DEFAULT '',
  `built_in` tinyint(1) NOT NULL DEFAULT '0',
  `root_role` tinyint(1) NOT NULL DEFAULT '0',
  `default_role` tinyint(1) NOT NULL DEFAULT '0',
  `status` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ACTIVE',
  `data_scope` varchar(30) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'SELF',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_role_code` (`code`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_role`
--

LOCK TABLES `sys_role` WRITE;
/*!40000 ALTER TABLE `sys_role` DISABLE KEYS */;
INSERT INTO `sys_role` VALUES (1,'USER','普通用户','浏览图鉴、记录观鸟并参与社区互动',1,0,1,'ACTIVE','SELF','2026-12-05 05:10:13','2026-12-05 05:10:13'),(2,'ADMIN','管理员','查看用户与业务数据，进入管理后台',1,0,0,'ACTIVE','DEPT_AND_CHILD','2026-12-05 05:10:13','2026-12-05 05:10:13'),(3,'SUPER_ADMIN','超级管理员','拥有全部权限并负责角色与权限分配',1,1,0,'ACTIVE','ALL','2026-12-05 05:10:13','2026-12-05 05:10:13');
/*!40000 ALTER TABLE `sys_role` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_role_data_scope_dept`
--

DROP TABLE IF EXISTS `sys_role_data_scope_dept`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_role_data_scope_dept` (
  `role_id` int unsigned NOT NULL,
  `department_id` int unsigned NOT NULL,
  PRIMARY KEY (`role_id`,`department_id`),
  KEY `fk_role_data_scope_department` (`department_id`),
  CONSTRAINT `fk_role_data_scope_department` FOREIGN KEY (`department_id`) REFERENCES `sys_department` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_role_data_scope_role` FOREIGN KEY (`role_id`) REFERENCES `sys_role` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_role_data_scope_dept`
--

LOCK TABLES `sys_role_data_scope_dept` WRITE;
/*!40000 ALTER TABLE `sys_role_data_scope_dept` DISABLE KEYS */;
/*!40000 ALTER TABLE `sys_role_data_scope_dept` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_role_permission`
--

DROP TABLE IF EXISTS `sys_role_permission`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_role_permission` (
  `role_id` int unsigned NOT NULL,
  `permission_id` int unsigned NOT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`role_id`,`permission_id`),
  KEY `idx_sys_role_permission_permission` (`permission_id`),
  CONSTRAINT `fk_sys_role_permission_permission` FOREIGN KEY (`permission_id`) REFERENCES `sys_permission` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_sys_role_permission_role` FOREIGN KEY (`role_id`) REFERENCES `sys_role` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_role_permission`
--

LOCK TABLES `sys_role_permission` WRITE;
/*!40000 ALTER TABLE `sys_role_permission` DISABLE KEYS */;
INSERT INTO `sys_role_permission` VALUES (1,1,'2026-12-05 05:10:13'),(1,2,'2026-12-05 05:10:13'),(1,3,'2026-12-05 05:10:13'),(1,4,'2026-12-05 05:10:13'),(1,5,'2026-12-05 05:10:13'),(1,6,'2026-12-05 05:10:13'),(1,7,'2026-12-05 05:10:13'),(1,8,'2026-12-05 05:10:13'),(1,9,'2026-12-05 05:10:13'),(1,10,'2026-12-05 05:10:13'),(1,11,'2026-12-05 05:10:13'),(1,12,'2026-12-05 05:10:13'),(2,1,'2026-12-05 05:10:13'),(2,2,'2026-12-05 05:10:13'),(2,3,'2026-12-05 05:10:13'),(2,4,'2026-12-05 05:10:13'),(2,5,'2026-12-05 05:10:13'),(2,6,'2026-12-05 05:10:13'),(2,7,'2026-12-05 05:10:13'),(2,8,'2026-12-05 05:10:13'),(2,9,'2026-12-05 05:10:13'),(2,10,'2026-12-05 05:10:13'),(2,11,'2026-12-05 05:10:13'),(2,12,'2026-12-05 05:10:13'),(2,13,'2026-12-05 05:10:13'),(2,14,'2026-12-05 05:10:13'),(2,15,'2026-12-05 05:10:13'),(3,1,'2026-12-05 05:10:13'),(3,2,'2026-12-05 05:10:13'),(3,3,'2026-12-05 05:10:13'),(3,4,'2026-12-05 05:10:13'),(3,5,'2026-12-05 05:10:13'),(3,6,'2026-12-05 05:10:13'),(3,7,'2026-12-05 05:10:13'),(3,8,'2026-12-05 05:10:13'),(3,9,'2026-12-05 05:10:13'),(3,10,'2026-12-05 05:10:13'),(3,11,'2026-12-05 05:10:13'),(3,12,'2026-12-05 05:10:13'),(3,13,'2026-12-05 05:10:13'),(3,14,'2026-12-05 05:10:13'),(3,15,'2026-12-05 05:10:13'),(3,16,'2026-12-05 05:10:13');
/*!40000 ALTER TABLE `sys_role_permission` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_user_department`
--

DROP TABLE IF EXISTS `sys_user_department`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_user_department` (
  `user_id` int unsigned NOT NULL,
  `department_id` int unsigned NOT NULL,
  `created_at` timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`user_id`,`department_id`),
  KEY `idx_user_department_department` (`department_id`),
  CONSTRAINT `fk_user_department_department` FOREIGN KEY (`department_id`) REFERENCES `sys_department` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_user_department_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_user_department`
--

LOCK TABLES `sys_user_department` WRITE;
/*!40000 ALTER TABLE `sys_user_department` DISABLE KEYS */;
INSERT INTO `sys_user_department` VALUES (1,1,'2026-12-05 05:02:45'),(2,1,'2026-12-05 05:02:45'),(3,1,'2026-12-05 05:02:45'),(4,1,'2026-12-05 05:02:45'),(5,1,'2026-12-05 05:02:45'),(9,1,'2026-12-05 05:02:45'),(10,1,'2026-12-05 05:03:43');
/*!40000 ALTER TABLE `sys_user_department` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `sys_user_role`
--

DROP TABLE IF EXISTS `sys_user_role`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_user_role` (
  `user_id` int unsigned NOT NULL,
  `role_id` int unsigned NOT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`user_id`,`role_id`),
  KEY `idx_sys_user_role_role` (`role_id`),
  CONSTRAINT `fk_sys_user_role_role` FOREIGN KEY (`role_id`) REFERENCES `sys_role` (`id`) ON DELETE CASCADE,
  CONSTRAINT `fk_sys_user_role_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_user_role`
--

LOCK TABLES `sys_user_role` WRITE;
/*!40000 ALTER TABLE `sys_user_role` DISABLE KEYS */;
INSERT INTO `sys_user_role` VALUES (1,1,'2026-12-05 05:02:45'),(2,1,'2026-12-05 05:02:45'),(3,1,'2026-12-05 05:02:45'),(4,1,'2026-12-05 05:02:45'),(5,1,'2026-12-05 05:02:45'),(9,1,'2026-12-05 05:02:45'),(10,3,'2026-12-05 05:02:46');
/*!40000 ALTER TABLE `sys_user_role` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `users`
--

DROP TABLE IF EXISTS `users`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `users` (
  `id` int unsigned NOT NULL AUTO_INCREMENT,
  `username` varchar(32) COLLATE utf8mb4_unicode_ci NOT NULL,
  `nickname` varchar(32) COLLATE utf8mb4_unicode_ci DEFAULT '',
  `password` varchar(255) COLLATE utf8mb4_unicode_ci NOT NULL,
  `email` varchar(254) COLLATE utf8mb4_unicode_ci DEFAULT NULL,
  `status` varchar(20) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'ACTIVE',
  `avatar` varchar(255) COLLATE utf8mb4_unicode_ci DEFAULT '',
  `bio` text COLLATE utf8mb4_unicode_ci,
  `quiz_high_score` int DEFAULT '0',
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `last_login_time` timestamp NULL DEFAULT NULL,
  `password_changed_at` timestamp NULL DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `username` (`username`),
  UNIQUE KEY `uk_users_email` (`email`),
  KEY `idx_username` (`username`)
) ENGINE=InnoDB AUTO_INCREMENT=11 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `users`
--

LOCK TABLES `users` WRITE;
/*!40000 ALTER TABLE `users` DISABLE KEYS */;
INSERT INTO `users` VALUES (1,'xxx','孙笑川','$2a$10$9lJlU32xe.z5.vG0DzyTe.ved6mDkpZXCebWXYLjVI1yw8To15QyG',NULL,'ACTIVE','','我是尸体',0,'2026-07-05 13:30:09','2026-07-05 13:30:09',NULL,NULL),(2,'zzz','濡湿小镰刀','$2a$10$JyzJN4UZXgKW0lsPTogYseREa8xVKQqnd6VFfsoOY.zReW5wTSiUi',NULL,'ACTIVE','','',0,'2026-07-05 14:29:46','2026-07-05 14:29:46',NULL,NULL),(3,'ccc','乌薪王葛温','$2a$10$CdZSupcGVdoSDDHTLyOyTebqgNJUPapjmF0fMuTHUzVpprUjLBPN2',NULL,'ACTIVE','','',0,'2026-07-05 14:40:28','2026-07-05 14:40:28',NULL,NULL),(4,'vvv','古明地恋','$2a$10$BNcslz0AUvq4jPH7H46uMe9muECfYA3APkJRquZ0wlGuy4OpSi/Q.',NULL,'ACTIVE','','',0,'2026-07-05 14:48:01','2026-07-05 14:48:01',NULL,NULL),(5,'wwww','','$2a$10$3aOvdOiifj4eWHmBrCrUKOGyfwwZxr2MMhZuNq/KafeeirAlFuCMO',NULL,'ACTIVE','',NULL,0,'2026-10-13 01:09:03','2026-10-13 01:09:03',NULL,NULL),(9,'aa','','$2a$10$0aK26Gwvktgvo4mkugpLa.LqC.tp3hF5ziGYI67hYOsmKvPZ/pM.W',NULL,'ACTIVE','',NULL,0,'2026-11-08 12:11:16','2026-11-08 12:11:16',NULL,NULL),(10,'admin','系统管理员','$2a$10$RLe/EmTzfEo7YoJQ9SlCKe/NH9/TdI613YW84My03Um8ykW2Y/Zim','admin@example.com','ACTIVE','',NULL,0,'2026-12-05 05:02:46','2026-12-05 05:02:46','2026-12-05 05:10:25',NULL);
/*!40000 ALTER TABLE `users` ENABLE KEYS */;
UNLOCK TABLES;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-12-05 13:44:58
