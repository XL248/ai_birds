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
) ENGINE=InnoDB AUTO_INCREMENT=33 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `bird_order`
--

LOCK TABLES `bird_order` WRITE;
/*!40000 ALTER TABLE `bird_order` DISABLE KEYS */;
INSERT INTO `bird_order` VALUES (1,'PASSERIFORMES','闆�褰㈢洰','Passeriformes',10),(2,'ANSERIFORMES','闆佸舰鐩�','Anseriformes',20),(3,'PELECANIFORMES','楣堝舰鐩�','Pelecaniformes',30),(4,'CHARADRIIFORMES','楦诲舰鐩�','Charadriiformes',40),(5,'ACCIPITRIFORMES','楣板舰鐩�','Accipitriformes',50),(6,'FALCONIFORMES','闅煎舰鐩�','Falconiformes',60),(7,'STRIGIFORMES','楦舰鐩�','Strigiformes',70),(8,'COLUMBIFORMES','楦藉舰鐩�','Columbiformes',80),(9,'GALLIFORMES','楦″舰鐩�','Galliformes',90),(10,'GRUIFORMES','楣ゅ舰鐩�','Gruiformes',100),(11,'CORACIIFORMES','浣涙硶鍍х洰','Coraciiformes',110),(12,'PICIFORMES','鍟勬湪楦熺洰','Piciformes',120),(13,'APODIFORMES','闆ㄧ嚂鐩�','Apodiformes',130),(14,'CUCULIFORMES','楣冨舰鐩�','Cuculiformes',140),(15,'PODICIPEDIFORMES','浯欎礃鐩�','Podicipediformes',150),(16,'CICONIIFORMES','楣冲舰鐩�','Ciconiiformes',160);
/*!40000 ALTER TABLE `bird_order` ENABLE KEYS */;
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
) ENGINE=InnoDB AUTO_INCREMENT=69 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `bird_family`
--

LOCK TABLES `bird_family` WRITE;
/*!40000 ALTER TABLE `bird_family` DISABLE KEYS */;
INSERT INTO `bird_family` VALUES (1,1,'CORVIDAE','楦︾','Corvidae',10),(2,1,'PARIDAE','灞遍泙绉�','Paridae',20),(3,1,'HIRUNDINIDAE','鐕曠','Hirundinidae',30),(4,1,'PASSERIDAE','楹婚泙绉�','Passeridae',40),(5,1,'MUSCICAPIDAE','楣熺','Muscicapidae',50),(6,1,'TURDIDAE','楦','Turdidae',60),(7,1,'MOTACILLIDAE','楣￠赴绉�','Motacillidae',70),(8,1,'LANIIDAE','浼姵绉�','Laniidae',80),(9,1,'STURNIDAE','妞嬮笩绉�','Sturnidae',90),(10,1,'LEIOTHRICHIDAE','鍣箾绉�','Leiothrichidae',100),(11,1,'AEGITHALIDAE','闀垮熬灞遍泙绉�','Aegithalidae',110),(12,1,'PHYLLOSCOPIDAE','鏌宠幒绉�','Phylloscopidae',120),(13,1,'FRINGILLIDAE','鐕曢泙绉�','Fringillidae',130),(14,1,'EMBERIZIDAE','楣�绉�','Emberizidae',140),(15,1,'PYCNONOTIDAE','楣庣','Pycnonotidae',150),(16,2,'ANATIDAE','楦','Anatidae',10),(17,3,'ARDEIDAE','楣','Ardeidae',10),(18,3,'THRESKIORNITHIDAE','楣','Threskiornithidae',20),(19,4,'LARIDAE','楦ョ','Laridae',10),(20,4,'CHARADRIIDAE','楦荤','Charadriidae',20),(21,4,'SCOLOPACIDAE','楣','Scolopacidae',30),(22,5,'ACCIPITRIDAE','楣扮','Accipitridae',10),(23,6,'FALCONIDAE','闅肩','Falconidae',10),(24,7,'STRIGIDAE','楦遍府绉�','Strigidae',10),(25,8,'COLUMBIDAE','楦犻附绉�','Columbidae',10),(26,9,'PHASIANIDAE','闆夌','Phasianidae',10),(27,10,'RALLIDAE','绉ч浮绉�','Rallidae',10),(28,10,'GRUIDAE','楣ょ','Gruidae',20),(29,11,'ALCEDINIDAE','缈犻笩绉�','Alcedinidae',10),(30,12,'PICIDAE','鍟勬湪楦熺','Picidae',10),(31,13,'APODIDAE','闆ㄧ嚂绉�','Apodidae',10),(32,14,'CUCULIDAE','鏉滈箖绉�','Cuculidae',10),(33,15,'PODICIPEDIDAE','浯欎礃绉�','Podicipedidae',10),(34,16,'CICONIIDAE','楣崇','Ciconiidae',10);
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
) ENGINE=InnoDB AUTO_INCREMENT=17 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `bird_habitat`
--

LOCK TABLES `bird_habitat` WRITE;
/*!40000 ALTER TABLE `bird_habitat` DISABLE KEYS */;
INSERT INTO `bird_habitat` VALUES (1,'WETLAND','婀垮湴',10),(2,'WATER','姘村煙',20),(3,'FOREST','妫灄',30),(4,'CITY','鍩庡競',40),(5,'FARMLAND','鍐滅敯',50),(6,'GRASSLAND','鑽夊師',60),(7,'MOUNTAIN','灞卞湴',70),(8,'COAST','娴峰哺',80);
/*!40000 ALTER TABLE `bird_habitat` ENABLE KEYS */;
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
) ENGINE=InnoDB AUTO_INCREMENT=175 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `bird_species`
--

LOCK TABLES `bird_species` WRITE;
/*!40000 ALTER TABLE `bird_species` DISABLE KEYS */;
INSERT INTO `bird_species` VALUES (1,1,'magpie','鍠滈箠','Pica serica','','Pica','','xique','xq',NULL,'/image/0031.jpeg','甯歌','鐣欓笩','涓夋湁鍚嶅綍',1,1,'鍠滈箠  Pica serica  xique xq 楦︾ 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(2,1,'azure-winged-magpie','鐏板枩楣�','Cyanopica cyanus','','Cyanopica','','','',NULL,'','甯歌','鐣欓笩','涓夋湁鍚嶅綍',1,1,'鐏板枩楣�  Cyanopica cyanus    楦︾ 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(3,1,'large-billed-crow','澶у槾涔岄甫','Corvus macrorhynchos','','Corvus','','','',NULL,'','杈冨父瑙�','鐣欓笩','涓夋湁鍚嶅綍',0,1,'澶у槾涔岄甫  Corvus macrorhynchos    楦︾ 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(4,2,'great-tit','澶у北闆�','Parus minor','','Parus','','dashanque','dsq',NULL,'/image/灞忓箷鎴浘%202026-07-01%20105711.png','甯歌','鐣欓笩','涓夋湁鍚嶅綍',1,1,'澶у北闆�  Parus minor  dashanque dsq 灞遍泙绉� 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(5,2,'marsh-tit','娌兼辰灞遍泙','Poecile palustris','','Poecile','','','',NULL,'','杈冨父瑙�','鐣欓笩','涓夋湁鍚嶅綍',0,1,'娌兼辰灞遍泙  Poecile palustris    灞遍泙绉� 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(6,2,'yellow-bellied-tit','榛勮吂灞遍泙','Pardaliparus venustulus','','Pardaliparus','','','',NULL,'','杈冨父瑙�','鐣欓笩','涓夋湁鍚嶅綍',0,1,'榛勮吂灞遍泙  Pardaliparus venustulus    灞遍泙绉� 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(7,3,'barn-swallow','瀹剁嚂','Hirundo rustica','','Hirundo','','','',NULL,'','甯歌','澶忓�欓笩','涓夋湁鍚嶅綍',1,1,'瀹剁嚂  Hirundo rustica    鐕曠 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(8,3,'red-rumped-swallow','閲戣叞鐕�','Cecropis daurica','','Cecropis','','','',NULL,'','甯歌','澶忓�欓笩','涓夋湁鍚嶅綍',0,1,'閲戣叞鐕�  Cecropis daurica    鐕曠 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(9,4,'tree-sparrow','鏍戦夯闆�','Passer montanus','','Passer','','shumague','smq',NULL,'/image/0041.png','甯歌','鐣欓笩','涓夋湁鍚嶅綍',1,1,'鏍戦夯闆�  Passer montanus  shumague smq 楹婚泙绉� 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(10,4,'russet-sparrow','灞遍夯闆�','Passer cinnamomeus','','Passer','','','',NULL,'','杈冨父瑙�','鐣欓笩','涓夋湁鍚嶅綍',0,1,'灞遍夯闆�  Passer cinnamomeus    楹婚泙绉� 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(11,5,'red-tailed-water-redstart','绾㈠熬姘撮覆','Phoenicurus fuliginosus','','Phoenicurus','','','',NULL,'/image/rj_shuiqu.jpg','甯歌','鐣欓笩','涓夋湁鍚嶅綍',1,1,'绾㈠熬姘撮覆  Phoenicurus fuliginosus    楣熺 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(12,5,'daurian-redstart','鍖楃孩灏鹃覆','Phoenicurus auroreus','','Phoenicurus','','','',NULL,'','甯歌','鍐�欓笩','涓夋湁鍚嶅綍',0,1,'鍖楃孩灏鹃覆  Phoenicurus auroreus    楣熺 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(13,5,'himalayan-redstart','绾㈣儊钃濆熬楦�','Tarsiger cyanurus','','Tarsiger','','','',NULL,'','杈冨父瑙�','鏃呴笩','涓夋湁鍚嶅綍',0,1,'绾㈣儊钃濆熬楦�  Tarsiger cyanurus    楣熺 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(14,6,'chinese-blackbird','涔岄斧','Turdus mandarinus','','Turdus','','','',NULL,'','甯歌','鐣欓笩','涓夋湁鍚嶅綍',1,1,'涔岄斧  Turdus mandarinus    楦 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(15,6,'grey-backed-thrush','鐏拌儗楦�','Turdus hortulorum','','Turdus','','','',NULL,'','杈冨父瑙�','鍐�欓笩','涓夋湁鍚嶅綍',0,1,'鐏拌儗楦�  Turdus hortulorum    楦 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(16,6,'naumanns-thrush','绾㈠熬鏂戦斧','Turdus naumanni','','Turdus','','','',NULL,'','杈冨父瑙�','鍐�欓笩','涓夋湁鍚嶅綍',0,1,'绾㈠熬鏂戦斧  Turdus naumanni    楦 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(17,7,'white-wagtail','鐧介埂楦�','Motacilla alba','','Motacilla','','','',NULL,'','甯歌','鐣欓笩','涓夋湁鍚嶅綍',1,1,'鐧介埂楦�  Motacilla alba    楣￠赴绉� 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(18,7,'eastern-yellow-wagtail','榛勯埂楦�','Motacilla tschutschensis','','Motacilla','','','',NULL,'','杈冨父瑙�','鏃呴笩','涓夋湁鍚嶅綍',0,1,'榛勯埂楦�  Motacilla tschutschensis    楣￠赴绉� 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(19,8,'long-tailed-shrike','妫曡儗浼姵','Lanius schach','','Lanius','','','',NULL,'/image/rj_bolao.jpg','甯歌','鐣欓笩','涓夋湁鍚嶅綍',1,1,'妫曡儗浼姵  Lanius schach    浼姵绉� 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(20,8,'brown-shrike','绾㈠熬浼姵','Lanius cristatus','','Lanius','','','',NULL,'','杈冨父瑙�','鏃呴笩','涓夋湁鍚嶅綍',0,1,'绾㈠熬浼姵  Lanius cristatus    浼姵绉� 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(21,9,'crested-myna','鍏摜','Acridotheres cristatellus','','Acridotheres','','','',NULL,'','甯歌','鐣欓笩','涓夋湁鍚嶅綍',1,1,'鍏摜  Acridotheres cristatellus    妞嬮笩绉� 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(22,9,'red-billed-starling','涓濆厜妞嬮笩','Spodiopsar sericeus','','Spodiopsar','','','',NULL,'','杈冨父瑙�','鐣欓笩','涓夋湁鍚嶅綍',0,1,'涓濆厜妞嬮笩  Spodiopsar sericeus    妞嬮笩绉� 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(23,10,'chinese-hwamei','鐢荤湁','Garrulax canorus','','Garrulax','','','',NULL,'','杈冨父瑙�','鐣欓笩','鍥藉浜岀骇',1,1,'鐢荤湁  Garrulax canorus    鍣箾绉� 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(24,10,'white-browed-laughingthrush','鐧介鍣箾','Pterorhinus sannio','','Pterorhinus','','','',NULL,'','杈冨父瑙�','鐣欓笩','涓夋湁鍚嶅綍',0,1,'鐧介鍣箾  Pterorhinus sannio    鍣箾绉� 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(25,11,'silver-throated-bushtit','閾跺枆闀垮熬灞遍泙','Aegithalos glaucogularis','','Aegithalos','','','',NULL,'','甯歌','鐣欓笩','涓夋湁鍚嶅綍',1,1,'閾跺枆闀垮熬灞遍泙  Aegithalos glaucogularis    闀垮熬灞遍泙绉� 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(26,12,'yellow-browed-warbler','榛勮叞鏌宠幒','Phylloscopus proregulus','','Phylloscopus','','','',NULL,'/image/rj_liuying.jpg','甯歌','鏃呴笩','涓夋湁鍚嶅綍',1,1,'榛勮叞鏌宠幒  Phylloscopus proregulus    鏌宠幒绉� 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(27,12,'dusky-warbler','瑜愭煶鑾�','Phylloscopus fuscatus','','Phylloscopus','','','',NULL,'','杈冨父瑙�','鏃呴笩','涓夋湁鍚嶅綍',0,1,'瑜愭煶鑾�  Phylloscopus fuscatus    鏌宠幒绉� 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(28,13,'oriental-greenfinch','閲戠繀闆�','Chloris sinica','','Chloris','','','',NULL,'','甯歌','鐣欓笩','涓夋湁鍚嶅綍',1,1,'閲戠繀闆�  Chloris sinica    鐕曢泙绉� 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(29,13,'brambling','鐕曢泙','Fringilla montifringilla','','Fringilla','','','',NULL,'','杈冨父瑙�','鍐�欓笩','涓夋湁鍚嶅綍',0,1,'鐕曢泙  Fringilla montifringilla    鐕曢泙绉� 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(30,14,'black-faced-bunting','鐏板ご楣�','Emberiza spodocephala','','Emberiza','','','',NULL,'','杈冨父瑙�','鏃呴笩','涓夋湁鍚嶅綍',1,1,'鐏板ご楣�  Emberiza spodocephala    楣�绉� 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(31,14,'tristrams-bunting','鐧界湁楣�','Emberiza tristrami','','Emberiza','','','',NULL,'','杈冨父瑙�','鏃呴笩','涓夋湁鍚嶅綍',0,1,'鐧界湁楣�  Emberiza tristrami    楣�绉� 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(32,15,'light-vented-bulbul','鐧藉ご楣�','Pycnonotus sinensis','','Pycnonotus','','baitoubei','btb',NULL,'/image/rj_baitoubei.jpg','甯歌','鐣欓笩','涓夋湁鍚嶅綍',1,1,'鐧藉ご楣�  Pycnonotus sinensis  baitoubei btb 楣庣 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(33,15,'red-whiskered-bulbul','绾㈣�抽箮','Pycnonotus jocosus','','Pycnonotus','','','',NULL,'','杈冨父瑙�','鐣欓笩','涓夋湁鍚嶅綍',0,1,'绾㈣�抽箮  Pycnonotus jocosus    楣庣 闆�褰㈢洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(34,16,'mallard','缁垮ご楦�','Anas platyrhynchos','','Anas','','lvtouya','lty',NULL,'/image/0052.png','甯歌','鍐�欓笩','涓夋湁鍚嶅綍',1,1,'缁垮ご楦�  Anas platyrhynchos  lvtouya lty 楦 闆佸舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(35,16,'eastern-spot-billed-duck','鏂戝槾楦�','Anas zonorhyncha','','Anas','','','',NULL,'','甯歌','鐣欓笩','涓夋湁鍚嶅綍',0,1,'鏂戝槾楦�  Anas zonorhyncha    楦 闆佸舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(36,16,'mandarin-duck','楦抽腐','Aix galericulata','','Aix','','','',NULL,'','杈冨父瑙�','鐣欓笩','鍥藉浜岀骇',1,1,'楦抽腐  Aix galericulata    楦 闆佸舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(37,16,'swan-goose','楦块泚','Anser cygnoides','','Anser','','','',NULL,'','杈冨父瑙�','鍐�欓笩','鍥藉浜岀骇',0,1,'楦块泚  Anser cygnoides    楦 闆佸舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(38,16,'ruddy-shelduck','璧ら夯楦�','Tadorna ferruginea','','Tadorna','','','',NULL,'','甯歌','鍐�欓笩','涓夋湁鍚嶅綍',0,1,'璧ら夯楦�  Tadorna ferruginea    楦 闆佸舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(39,17,'night-heron','澶滈弓','Nycticorax nycticorax','','Nycticorax','','yelu','yl',NULL,'/image/ye1.gif','甯歌','鐣欓笩','涓夋湁鍚嶅綍',1,1,'澶滈弓  Nycticorax nycticorax  yelu yl 楣 楣堝舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(40,17,'grey-heron','鑻嶉弓','Ardea cinerea','','Ardea','','','',NULL,'','甯歌','鐣欓笩','涓夋湁鍚嶅綍',1,1,'鑻嶉弓  Ardea cinerea    楣 楣堝舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(41,17,'little-egret','鐧介弓','Egretta garzetta','','Egretta','','','',NULL,'','甯歌','鐣欓笩','涓夋湁鍚嶅綍',1,1,'鐧介弓  Egretta garzetta    楣 楣堝舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(42,17,'chinese-pond-heron','姹犻弓','Ardeola bacchus','','Ardeola','','','',NULL,'','甯歌','澶忓�欓笩','涓夋湁鍚嶅綍',0,1,'姹犻弓  Ardeola bacchus    楣 楣堝舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(43,17,'cattle-egret','鐗涜儗楣�','Bubulcus ibis','','Bubulcus','','','',NULL,'','杈冨父瑙�','澶忓�欓笩','涓夋湁鍚嶅綍',0,1,'鐗涜儗楣�  Bubulcus ibis    楣 楣堝舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(44,18,'crested-ibis','鏈遍巩','Nipponia nippon','','Nipponia','','','',NULL,'','灏戣','鐣欓笩','鍥藉涓�绾�',1,1,'鏈遍巩  Nipponia nippon    楣 楣堝舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(45,18,'eurasian-spoonbill','鐧界惖楣�','Platalea leucorodia','','Platalea','','','',NULL,'','杈冨父瑙�','鍐�欓笩','鍥藉浜岀骇',0,1,'鐧界惖楣�  Platalea leucorodia    楣 楣堝舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(46,19,'black-headed-gull','绾㈠槾楦�','Chroicocephalus ridibundus','','Chroicocephalus','','hongzuio','hzo',NULL,'/image/0029.png','甯歌','鍐�欓笩','涓夋湁鍚嶅綍',1,1,'绾㈠槾楦�  Chroicocephalus ridibundus  hongzuio hzo 楦ョ 楦诲舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(47,19,'brown-headed-gull','妫曞ご楦�','Chroicocephalus brunnicephalus','','Chroicocephalus','','','',NULL,'','杈冨父瑙�','鍐�欓笩','涓夋湁鍚嶅綍',0,1,'妫曞ご楦�  Chroicocephalus brunnicephalus    楦ョ 楦诲舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(48,19,'herring-gull','閾堕弗','Larus argentatus','','Larus','','','',NULL,'','杈冨父瑙�','鍐�欓笩','涓夋湁鍚嶅綍',0,1,'閾堕弗  Larus argentatus    楦ョ 楦诲舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(49,20,'little-ringed-plover','閲戠湺楦�','Charadrius dubius','','Charadrius','','','',NULL,'','甯歌','澶忓�欓笩','涓夋湁鍚嶅綍',1,1,'閲戠湺楦�  Charadrius dubius    楦荤 楦诲舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(50,20,'kentish-plover','鐜楦�','Charadrius alexandrinus','','Charadrius','','','',NULL,'','杈冨父瑙�','鐣欓笩','涓夋湁鍚嶅綍',0,1,'鐜楦�  Charadrius alexandrinus    楦荤 楦诲舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(51,21,'common-greenshank','闈掕剼楣�','Tringa nebularia','','Tringa','','','',NULL,'','杈冨父瑙�','鏃呴笩','涓夋湁鍚嶅綍',1,1,'闈掕剼楣�  Tringa nebularia    楣 楦诲舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(52,21,'green-sandpiper','鐧借叞鑽夐宫','Tringa ochropus','','Tringa','','','',NULL,'','杈冨父瑙�','鍐�欓笩','涓夋湁鍚嶅綍',0,1,'鐧借叞鑽夐宫  Tringa ochropus    楣 楦诲舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(53,22,'black-kite','榛戦涪','Milvus migrans','','Milvus','','','',NULL,'','杈冨父瑙�','鐣欓笩','鍥藉浜岀骇',1,1,'榛戦涪  Milvus migrans    楣扮 楣板舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(54,22,'eurasian-sparrowhawk','闆�楣�','Accipiter nisus','','Accipiter','','','',NULL,'','杈冨父瑙�','鍐�欓笩','鍥藉浜岀骇',0,1,'闆�楣�  Accipiter nisus    楣扮 楣板舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(55,22,'eastern-buzzard','鏅�氶禑','Buteo japonicus','','Buteo','','','',NULL,'','杈冨父瑙�','鍐�欓笩','鍥藉浜岀骇',0,1,'鏅�氶禑  Buteo japonicus    楣扮 楣板舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(56,22,'white-tailed-eagle','鐧藉熬娴烽洉','Haliaeetus albicilla','','Haliaeetus','','','',NULL,'','缃曡','鍐�欓笩','鍥藉涓�绾�',1,1,'鐧藉熬娴烽洉  Haliaeetus albicilla    楣扮 楣板舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(57,23,'common-kestrel','绾㈤毤','Falco tinnunculus','','Falco','','hongsun','hs',NULL,'/image/rj_sun.jpg','甯歌','鐣欓笩','鍥藉浜岀骇',1,1,'绾㈤毤  Falco tinnunculus  hongsun hs 闅肩 闅煎舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(58,23,'peregrine-falcon','娓搁毤','Falco peregrinus','','Falco','','','',NULL,'','杈冨父瑙�','鐣欓笩','鍥藉浜岀骇',1,1,'娓搁毤  Falco peregrinus    闅肩 闅煎舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(59,23,'eurasian-hobby','鐕曢毤','Falco subbuteo','','Falco','','','',NULL,'','杈冨父瑙�','澶忓�欓笩','鍥藉浜岀骇',0,1,'鐕曢毤  Falco subbuteo    闅肩 闅煎舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(60,24,'eurasian-eagle-owl','闆曢府','Bubo bubo','','Bubo','','','',NULL,'','杈冨父瑙�','鐣欓笩','鍥藉浜岀骇',1,1,'闆曢府  Bubo bubo    楦遍府绉� 楦舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(61,24,'long-eared-owl','闀胯�抽府','Asio otus','','Asio','','','',NULL,'','杈冨父瑙�','鍐�欓笩','鍥藉浜岀骇',1,1,'闀胯�抽府  Asio otus    楦遍府绉� 楦舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(62,24,'collared-scops-owl','棰嗚楦�','Otus lettia','','Otus','','','',NULL,'','杈冨父瑙�','鐣欓笩','鍥藉浜岀骇',0,1,'棰嗚楦�  Otus lettia    楦遍府绉� 楦舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(63,25,'spotted-dove','鐝犻鏂戦笭','Spilopelia chinensis','','Spilopelia','','','',NULL,'/image/rj_banjiu.png','甯歌','鐣欓笩','涓夋湁鍚嶅綍',1,1,'鐝犻鏂戦笭  Spilopelia chinensis    楦犻附绉� 楦藉舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(64,25,'oriental-turtle-dove','灞辨枒楦�','Streptopelia orientalis','','Streptopelia','','','',NULL,'','甯歌','鐣欓笩','涓夋湁鍚嶅綍',1,1,'灞辨枒楦�  Streptopelia orientalis    楦犻附绉� 楦藉舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(65,25,'hill-pigeon','宀╅附','Columba rupestris','','Columba','','','',NULL,'','杈冨父瑙�','鐣欓笩','涓夋湁鍚嶅綍',0,1,'宀╅附  Columba rupestris    楦犻附绉� 楦藉舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(66,26,'common-pheasant','鐜闆�','Phasianus colchicus','','Phasianus','','','',NULL,'','甯歌','鐣欓笩','涓夋湁鍚嶅綍',1,1,'鐜闆�  Phasianus colchicus    闆夌 楦″舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(67,26,'golden-pheasant','绾㈣吂閿﹂浮','Chrysolophus pictus','','Chrysolophus','','','',NULL,'','杈冨父瑙�','鐣欓笩','鍥藉浜岀骇',1,1,'绾㈣吂閿﹂浮  Chrysolophus pictus    闆夌 楦″舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(68,26,'chukar-partridge','鐭抽浮','Alectoris chukar','','Alectoris','','','',NULL,'','杈冨父瑙�','鐣欓笩','涓夋湁鍚嶅綍',0,1,'鐭抽浮  Alectoris chukar    闆夌 楦″舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(69,27,'common-moorhen','榛戞按楦�','Gallinula chloropus','','Gallinula','','','',NULL,'','甯歌','鐣欓笩','涓夋湁鍚嶅綍',1,1,'榛戞按楦�  Gallinula chloropus    绉ч浮绉� 楣ゅ舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(70,27,'eurasian-coot','鐧介椤�','Fulica atra','','Fulica','','','',NULL,'','甯歌','鍐�欓笩','涓夋湁鍚嶅綍',1,1,'鐧介椤�  Fulica atra    绉ч浮绉� 楣ゅ舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(71,27,'brown-cheeked-rail','鏅�氱Ё楦�','Rallus indicus','','Rallus','','','',NULL,'','杈冨父瑙�','鏃呴笩','涓夋湁鍚嶅綍',0,1,'鏅�氱Ё楦�  Rallus indicus    绉ч浮绉� 楣ゅ舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(72,28,'red-crowned-crane','涓归《楣�','Grus japonensis','','Grus','','','',NULL,'','灏戣','鍐�欓笩','鍥藉涓�绾�',1,1,'涓归《楣�  Grus japonensis    楣ょ 楣ゅ舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(73,28,'common-crane','鐏伴工','Grus grus','','Grus','','','',NULL,'','杈冨父瑙�','鍐�欓笩','鍥藉浜岀骇',1,1,'鐏伴工  Grus grus    楣ょ 楣ゅ舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(74,29,'common-kingfisher','鏅�氱繝楦�','Alcedo atthis','','Alcedo','','','',NULL,'','杈冨父瑙�','鐣欓笩','涓夋湁鍚嶅綍',1,1,'鏅�氱繝楦�  Alcedo atthis    缈犻笩绉� 浣涙硶鍍х洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(75,29,'white-throated-kingfisher','鐧借兏缈＄繝','Halcyon smyrnensis','','Halcyon','','','',NULL,'','杈冨父瑙�','鐣欓笩','鍥藉浜岀骇',0,1,'鐧借兏缈＄繝  Halcyon smyrnensis    缈犻笩绉� 浣涙硶鍍х洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(76,30,'great-spotted-woodpecker','澶ф枒鍟勬湪楦�','Dendrocopos major','','Dendrocopos','','','',NULL,'','甯歌','鐣欓笩','涓夋湁鍚嶅綍',1,1,'澶ф枒鍟勬湪楦�  Dendrocopos major    鍟勬湪楦熺 鍟勬湪楦熺洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(77,30,'grey-headed-woodpecker','鐏板ご缁垮晞鏈ㄩ笩','Picus canus','','Picus','','','',NULL,'','杈冨父瑙�','鐣欓笩','涓夋湁鍚嶅綍',0,1,'鐏板ご缁垮晞鏈ㄩ笩  Picus canus    鍟勬湪楦熺 鍟勬湪楦熺洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(78,30,'pygmy-woodpecker','鏄熷ご鍟勬湪楦�','Yungipicus canicapillus','','Yungipicus','','','',NULL,'','杈冨父瑙�','鐣欓笩','涓夋湁鍚嶅綍',0,1,'鏄熷ご鍟勬湪楦�  Yungipicus canicapillus    鍟勬湪楦熺 鍟勬湪楦熺洰','2026-12-05 05:02:44','2026-12-05 05:02:44'),(79,31,'common-swift','鏅�氶洦鐕�','Apus apus','','Apus','','','',NULL,'','甯歌','澶忓�欓笩','涓夋湁鍚嶅綍',1,1,'鏅�氶洦鐕�  Apus apus    闆ㄧ嚂绉� 闆ㄧ嚂鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(80,31,'pacific-swift','鐧借叞闆ㄧ嚂','Apus pacificus','','Apus','','','',NULL,'','甯歌','澶忓�欓笩','涓夋湁鍚嶅綍',0,1,'鐧借叞闆ㄧ嚂  Apus pacificus    闆ㄧ嚂绉� 闆ㄧ嚂鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(81,32,'common-cuckoo','澶ф潨楣�','Cuculus canorus','','Cuculus','','','',NULL,'','甯歌','澶忓�欓笩','涓夋湁鍚嶅綍',1,1,'澶ф潨楣�  Cuculus canorus    鏉滈箖绉� 楣冨舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(82,32,'indian-cuckoo','鍥涘０鏉滈箖','Cuculus micropterus','','Cuculus','','','',NULL,'','杈冨父瑙�','澶忓�欓笩','涓夋湁鍚嶅綍',0,1,'鍥涘０鏉滈箖  Cuculus micropterus    鏉滈箖绉� 楣冨舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(83,32,'asian-koel','鍣箖','Eudynamys scolopaceus','','Eudynamys','','','',NULL,'','杈冨父瑙�','澶忓�欓笩','涓夋湁鍚嶅綍',0,1,'鍣箖  Eudynamys scolopaceus    鏉滈箖绉� 楣冨舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(84,33,'little-grebe','灏忎礄浯�','Tachybaptus ruficollis','','Tachybaptus','','','',NULL,'','甯歌','鐣欓笩','涓夋湁鍚嶅綍',1,1,'灏忎礄浯�  Tachybaptus ruficollis    浯欎礃绉� 浯欎礃鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(85,33,'great-crested-grebe','鍑ゅご浯欎礃','Podiceps cristatus','','Podiceps','','','',NULL,'','杈冨父瑙�','鍐�欓笩','涓夋湁鍚嶅綍',0,1,'鍑ゅご浯欎礃  Podiceps cristatus    浯欎礃绉� 浯欎礃鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(86,34,'oriental-stork','涓滄柟鐧介钩','Ciconia boyciana','','Ciconia','','','',NULL,'','灏戣','鍐�欓笩','鍥藉涓�绾�',1,1,'涓滄柟鐧介钩  Ciconia boyciana    楣崇 楣冲舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44'),(87,34,'black-stork','榛戦钩','Ciconia nigra','','Ciconia','','','',NULL,'','灏戣','鍐�欓笩','鍥藉涓�绾�',1,1,'榛戦钩  Ciconia nigra    楣崇 楣冲舰鐩�','2026-12-05 05:02:44','2026-12-05 05:02:44');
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
) ENGINE=InnoDB AUTO_INCREMENT=17 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `bird_photo`
--

LOCK TABLES `bird_photo` WRITE;
/*!40000 ALTER TABLE `bird_photo` DISABLE KEYS */;
INSERT INTO `bird_photo` VALUES (1,1,NULL,'OFFICIAL',NULL,'/image/0031.jpeg','/image/0031.jpeg','鍠滈箠图鉴主图','',NULL,'','PUBLIC','APPROVED',1,0,0,0,0,'2026-12-05 05:02:45','2026-12-05 05:02:45'),(2,4,NULL,'OFFICIAL',NULL,'/image/灞忓箷鎴浘%202026-07-01%20105711.png','/image/灞忓箷鎴浘%202026-07-01%20105711.png','澶у北闆�图鉴主图','',NULL,'','PUBLIC','APPROVED',1,0,0,0,0,'2026-12-05 05:02:45','2026-12-05 05:02:45'),(3,9,NULL,'OFFICIAL',NULL,'/image/0041.png','/image/0041.png','鏍戦夯闆�图鉴主图','',NULL,'','PUBLIC','APPROVED',1,0,0,0,0,'2026-12-05 05:02:45','2026-12-05 05:02:45'),(4,11,NULL,'OFFICIAL',NULL,'/image/rj_shuiqu.jpg','/image/rj_shuiqu.jpg','绾㈠熬姘撮覆图鉴主图','',NULL,'','PUBLIC','APPROVED',1,0,0,0,0,'2026-12-05 05:02:45','2026-12-05 05:02:45'),(5,19,NULL,'OFFICIAL',NULL,'/image/rj_bolao.jpg','/image/rj_bolao.jpg','妫曡儗浼姵图鉴主图','',NULL,'','PUBLIC','APPROVED',1,0,0,0,0,'2026-12-05 05:02:45','2026-12-05 05:02:45'),(6,26,NULL,'OFFICIAL',NULL,'/image/rj_liuying.jpg','/image/rj_liuying.jpg','榛勮叞鏌宠幒图鉴主图','',NULL,'','PUBLIC','APPROVED',1,0,0,0,0,'2026-12-05 05:02:45','2026-12-05 05:02:45'),(7,32,NULL,'OFFICIAL',NULL,'/image/rj_baitoubei.jpg','/image/rj_baitoubei.jpg','鐧藉ご楣�图鉴主图','',NULL,'','PUBLIC','APPROVED',1,0,0,0,0,'2026-12-05 05:02:45','2026-12-05 05:02:45'),(8,34,NULL,'OFFICIAL',NULL,'/image/0052.png','/image/0052.png','缁垮ご楦�图鉴主图','',NULL,'','PUBLIC','APPROVED',1,0,0,0,0,'2026-12-05 05:02:45','2026-12-05 05:02:45'),(9,39,NULL,'OFFICIAL',NULL,'/image/ye1.gif','/image/ye1.gif','澶滈弓图鉴主图','',NULL,'','PUBLIC','APPROVED',1,0,0,0,0,'2026-12-05 05:02:45','2026-12-05 05:02:45'),(10,46,NULL,'OFFICIAL',NULL,'/image/0029.png','/image/0029.png','绾㈠槾楦�图鉴主图','',NULL,'','PUBLIC','APPROVED',1,0,0,0,0,'2026-12-05 05:02:45','2026-12-05 05:02:45'),(11,57,NULL,'OFFICIAL',NULL,'/image/rj_sun.jpg','/image/rj_sun.jpg','绾㈤毤图鉴主图','',NULL,'','PUBLIC','APPROVED',1,0,0,0,0,'2026-12-05 05:02:45','2026-12-05 05:02:45'),(12,63,NULL,'OFFICIAL',NULL,'/image/rj_banjiu.png','/image/rj_banjiu.png','鐝犻鏂戦笭图鉴主图','',NULL,'','PUBLIC','APPROVED',1,0,0,0,0,'2026-12-05 05:02:45','2026-12-05 05:02:45');
/*!40000 ALTER TABLE `bird_photo` ENABLE KEYS */;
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
) ENGINE=InnoDB AUTO_INCREMENT=7 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_role`
--

LOCK TABLES `sys_role` WRITE;
/*!40000 ALTER TABLE `sys_role` DISABLE KEYS */;
INSERT INTO `sys_role` VALUES (1,'USER','鏅�氱敤鎴�','娴忚鍥鹃壌銆佽褰曡楦熷苟鍙備笌绀惧尯浜掑姩',1,0,1,'ACTIVE','SELF','2026-12-05 05:02:45','2026-12-05 05:02:45'),(2,'ADMIN','绠＄悊鍛�','鏌ョ湅鐢ㄦ埛涓庝笟鍔℃暟鎹紝杩涘叆绠＄悊鍚庡彴',1,0,0,'ACTIVE','DEPT_AND_CHILD','2026-12-05 05:02:45','2026-12-05 05:02:45'),(3,'SUPER_ADMIN','瓒呯骇绠＄悊鍛�','鎷ユ湁鍏ㄩ儴鏉冮檺骞惰礋璐ｈ鑹蹭笌鏉冮檺鍒嗛厤',1,1,0,'ACTIVE','ALL','2026-12-05 05:02:45','2026-12-05 05:02:45');
/*!40000 ALTER TABLE `sys_role` ENABLE KEYS */;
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
) ENGINE=InnoDB AUTO_INCREMENT=33 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_permission`
--

LOCK TABLES `sys_permission` WRITE;
/*!40000 ALTER TABLE `sys_permission` DISABLE KEYS */;
INSERT INTO `sys_permission` VALUES (1,'user.profile.read','鏌ョ湅涓汉妗ｆ','鐢ㄦ埛涓績','鏌ョ湅褰撳墠鐢ㄦ埛鐨勪釜浜鸿祫鏂�',10,1,'ACTIVE','LOW','2026-12-05 05:02:45'),(2,'user.profile.update','淇敼涓汉璧勬枡','鐢ㄦ埛涓績','淇敼鍏紑鏄电О鍜屼釜浜虹畝浠�',20,1,'ACTIVE','LOW','2026-12-05 05:02:45'),(3,'user.password.update','淇敼瀵嗙爜','鐢ㄦ埛涓績','淇敼褰撳墠璐﹀彿瀵嗙爜',30,1,'ACTIVE','LOW','2026-12-05 05:02:45'),(4,'social.checkin.read','鏌ョ湅瑙傚療璁板綍','瑙傞笩璁板綍','鏌ョ湅鑷繁鐨勯笩绫昏瀵熻褰�',40,1,'ACTIVE','LOW','2026-12-05 05:02:45'),(5,'social.checkin','绠＄悊瑙傚療璁板綍','瑙傞笩璁板綍','淇濆瓨鎴栧垹闄ら笩绫昏瀵熻褰�',50,1,'ACTIVE','LOW','2026-12-05 05:02:45'),(6,'social.favorite.read','鏌ョ湅鏀惰棌','瑙傞笩璁板綍','鏌ョ湅鑷繁鐨勬敹钘忕墿绉�',60,1,'ACTIVE','LOW','2026-12-05 05:02:45'),(7,'social.favorite','绠＄悊鏀惰棌','瑙傞笩璁板綍','鏀惰棌鎴栧彇娑堟敹钘忛笩绫�',70,1,'ACTIVE','LOW','2026-12-05 05:02:45'),(8,'social.comment.create','鍙戝竷瑙傚療璇勮','绀惧尯浜掑姩','鍦ㄩ笩绫昏鎯呴〉鍙戝竷璇勮',80,1,'ACTIVE','LOW','2026-12-05 05:02:45'),(9,'social.diary.create','鍙戝竷瑙傞笩鏃ヨ','绀惧尯浜掑姩','鍙戝竷鍏紑瑙傞笩鏃ヨ',90,1,'ACTIVE','LOW','2026-12-05 05:02:45'),(10,'social.achievements.read','鏌ョ湅鎴愬氨','绀惧尯浜掑姩','鏌ョ湅涓汉鎴愬氨寰界珷',100,1,'ACTIVE','LOW','2026-12-05 05:02:45'),(11,'ai.identify','浣跨敤 AI 楦熺被璇嗗埆','鏅鸿兘璇嗗埆','涓婁紶鍥剧墖璇嗗埆楦熺被鍊欓��',105,1,'ACTIVE','LOW','2026-12-05 05:02:45'),(12,'ai.chat','浣跨敤楦熺被鐭ヨ瘑闂瓟','鏅鸿兘璇嗗埆','璇㈤棶楦熺被鐭ヨ瘑骞剁户缁笂涓嬫枃瀵硅瘽',106,1,'ACTIVE','LOW','2026-12-05 05:02:45'),(13,'bird.catalog.manage','绠＄悊楦熺被鍥鹃壌','鏁版嵁绠＄悊','瀹℃牳鐗╃鍥剧墖鍜屾ā鍨嬫槧灏�',107,1,'ACTIVE','MEDIUM','2026-12-05 05:02:45'),(14,'admin.console.access','杩涘叆绠＄悊鍚庡彴','绯荤粺绠＄悊','鏍￠獙绠＄悊鍛樺悗鍙拌闂潈闄�',110,1,'ACTIVE','MEDIUM','2026-12-05 05:02:45'),(15,'admin.user.read','鏌ョ湅鐢ㄦ埛鎺堟潈','鏉冮檺绠＄悊','鏌ョ湅鐢ㄦ埛鍙婂叾瑙掕壊',120,1,'ACTIVE','LOW','2026-12-05 05:02:45'),(16,'admin.rbac.manage','绠＄悊瑙掕壊鏉冮檺','鏉冮檺绠＄悊','鍒嗛厤鐢ㄦ埛瑙掕壊鍜岃鑹叉潈闄�',130,1,'ACTIVE','HIGH','2026-12-05 05:02:45');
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
) ENGINE=InnoDB AUTO_INCREMENT=11 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_permission_package`
--

LOCK TABLES `sys_permission_package` WRITE;
/*!40000 ALTER TABLE `sys_permission_package` DISABLE KEYS */;
INSERT INTO `sys_permission_package` VALUES (1,'USER_BASIC','鐢ㄦ埛鍩虹鍖�','涓汉璧勬枡銆佽瀵熷拰鏀惰棌鐨勫熀纭�鏉冮檺','ACTIVE',10,'2026-12-05 05:02:45','2026-12-05 05:02:45'),(2,'FIELD_OBSERVER','閲庡瑙傚療鍖�','瑙傚療璁板綍銆佹敹钘忋�佽瘎璁哄拰鏃ヨ鏉冮檺','ACTIVE',20,'2026-12-05 05:02:45','2026-12-05 05:02:45'),(3,'AI_IDENTIFIER','AI 璇嗗埆鍖�','鎷嶇収璇嗗埆鍜屼汉宸ョ‘璁ゆ潈闄�','ACTIVE',30,'2026-12-05 05:02:45','2026-12-05 05:02:45'),(4,'CATALOG_REVIEWER','鐗╃瀹℃牳鍖�','鍚庡彴鍏ュ彛鍜岀墿绉嶈祫鏂欑淮鎶ゆ潈闄�','ACTIVE',40,'2026-12-05 05:02:45','2026-12-05 05:02:45'),(5,'RBAC_MANAGER','鏉冮檺绠＄悊鍖�','鍚庡彴鍏ュ彛鍜岃鑹叉潈闄愮淮鎶ゆ潈闄�','ACTIVE',50,'2026-12-05 05:02:45','2026-12-05 05:02:45');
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
INSERT INTO `sys_role_permission` VALUES (1,1,'2026-12-05 05:02:45'),(1,2,'2026-12-05 05:02:45'),(1,3,'2026-12-05 05:02:45'),(1,4,'2026-12-05 05:02:45'),(1,5,'2026-12-05 05:02:45'),(1,6,'2026-12-05 05:02:45'),(1,7,'2026-12-05 05:02:45'),(1,8,'2026-12-05 05:02:45'),(1,9,'2026-12-05 05:02:45'),(1,10,'2026-12-05 05:02:45'),(1,11,'2026-12-05 05:02:45'),(1,12,'2026-12-05 05:02:45'),(2,1,'2026-12-05 05:02:45'),(2,2,'2026-12-05 05:02:45'),(2,3,'2026-12-05 05:02:45'),(2,4,'2026-12-05 05:02:45'),(2,5,'2026-12-05 05:02:45'),(2,6,'2026-12-05 05:02:45'),(2,7,'2026-12-05 05:02:45'),(2,8,'2026-12-05 05:02:45'),(2,9,'2026-12-05 05:02:45'),(2,10,'2026-12-05 05:02:45'),(2,11,'2026-12-05 05:02:45'),(2,12,'2026-12-05 05:02:45'),(2,13,'2026-12-05 05:02:45'),(2,14,'2026-12-05 05:02:45'),(2,15,'2026-12-05 05:02:45'),(3,1,'2026-12-05 05:02:45'),(3,2,'2026-12-05 05:02:45'),(3,3,'2026-12-05 05:02:45'),(3,4,'2026-12-05 05:02:45'),(3,5,'2026-12-05 05:02:45'),(3,6,'2026-12-05 05:02:45'),(3,7,'2026-12-05 05:02:45'),(3,8,'2026-12-05 05:02:45'),(3,9,'2026-12-05 05:02:45'),(3,10,'2026-12-05 05:02:45'),(3,11,'2026-12-05 05:02:45'),(3,12,'2026-12-05 05:02:45'),(3,13,'2026-12-05 05:02:45'),(3,14,'2026-12-05 05:02:45'),(3,15,'2026-12-05 05:02:45'),(3,16,'2026-12-05 05:02:45');
/*!40000 ALTER TABLE `sys_role_permission` ENABLE KEYS */;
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
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_department`
--

LOCK TABLES `sys_department` WRITE;
/*!40000 ALTER TABLE `sys_department` DISABLE KEYS */;
INSERT INTO `sys_department` VALUES (1,NULL,'BIRDWATCHERS','瑙傞笩绀惧尯',NULL,'ACTIVE',1,10,'2026-12-05 05:02:45','2026-12-05 05:02:45');
/*!40000 ALTER TABLE `sys_department` ENABLE KEYS */;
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
INSERT INTO `users` VALUES (1,'xxx','孙笑川','$2a$10$9lJlU32xe.z5.vG0DzyTe.ved6mDkpZXCebWXYLjVI1yw8To15QyG',NULL,'ACTIVE','','我是尸体',0,'2026-07-05 13:30:09','2026-07-05 13:30:09',NULL,NULL),(2,'zzz','濡湿小镰刀','$2a$10$JyzJN4UZXgKW0lsPTogYseREa8xVKQqnd6VFfsoOY.zReW5wTSiUi',NULL,'ACTIVE','','',0,'2026-07-05 14:29:46','2026-07-05 14:29:46',NULL,NULL),(3,'ccc','乌薪王葛温','$2a$10$CdZSupcGVdoSDDHTLyOyTebqgNJUPapjmF0fMuTHUzVpprUjLBPN2',NULL,'ACTIVE','','',0,'2026-07-05 14:40:28','2026-07-05 14:40:28',NULL,NULL),(4,'vvv','古明地恋','$2a$10$BNcslz0AUvq4jPH7H46uMe9muECfYA3APkJRquZ0wlGuy4OpSi/Q.',NULL,'ACTIVE','','',0,'2026-07-05 14:48:01','2026-07-05 14:48:01',NULL,NULL),(5,'wwww','','$2a$10$3aOvdOiifj4eWHmBrCrUKOGyfwwZxr2MMhZuNq/KafeeirAlFuCMO',NULL,'ACTIVE','',NULL,0,'2026-10-13 01:09:03','2026-10-13 01:09:03',NULL,NULL),(9,'aa','','$2a$10$0aK26Gwvktgvo4mkugpLa.LqC.tp3hF5ziGYI67hYOsmKvPZ/pM.W',NULL,'ACTIVE','',NULL,0,'2026-11-08 12:11:16','2026-11-08 12:11:16',NULL,NULL),(10,'admin','系统管理员','$2a$10$RLe/EmTzfEo7YoJQ9SlCKe/NH9/TdI613YW84My03Um8ykW2Y/Zim','admin@example.com','ACTIVE','',NULL,0,'2026-12-05 05:02:46','2026-12-05 05:02:46','2026-12-05 05:04:06',NULL);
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

-- Dump completed on 2026-12-05 13:09:48
