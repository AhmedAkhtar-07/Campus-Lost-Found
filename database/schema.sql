/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;
DROP TABLE IF EXISTS `auctions`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `auctions` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `current_bid` decimal(12,2) DEFAULT NULL,
  `ends_at` datetime(6) NOT NULL,
  `final_price` decimal(12,2) DEFAULT NULL,
  `finder_confirmed_at` datetime(6) DEFAULT NULL,
  `minimum_bid_increment` decimal(12,2) NOT NULL,
  `payment_deadline` datetime(6) DEFAULT NULL,
  `starting_price` decimal(12,2) NOT NULL,
  `starts_at` datetime(6) NOT NULL,
  `status` enum('CANCELLED','COMPLETED','ENDED','LIVE','PAID') NOT NULL,
  `winner_confirmed_at` datetime(6) DEFAULT NULL,
  `current_bidder_id` bigint DEFAULT NULL,
  `finder_id` bigint NOT NULL,
  `found_report_id` bigint NOT NULL,
  `winner_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKa6987791k6iej3aexgkls56qi` (`found_report_id`),
  KEY `FKb0hsowwf7dafhvnpfk4g9h2mq` (`current_bidder_id`),
  KEY `FKeo5s1fhr5f4hslkvw5gx528o2` (`finder_id`),
  KEY `FKgueiqsr3d7x8kgdfva3ul8km2` (`winner_id`),
  CONSTRAINT `FKb0hsowwf7dafhvnpfk4g9h2mq` FOREIGN KEY (`current_bidder_id`) REFERENCES `users` (`id`),
  CONSTRAINT `FKeo5s1fhr5f4hslkvw5gx528o2` FOREIGN KEY (`finder_id`) REFERENCES `users` (`id`),
  CONSTRAINT `FKgueiqsr3d7x8kgdfva3ul8km2` FOREIGN KEY (`winner_id`) REFERENCES `users` (`id`),
  CONSTRAINT `FKiab6b7746vye500r3e7xydefg` FOREIGN KEY (`found_report_id`) REFERENCES `lost_found_reports` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `barter_listing_photos`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `barter_listing_photos` (
  `listing_id` bigint NOT NULL,
  `filename` varchar(100) NOT NULL,
  KEY `FKqq3blbl2sf2yeed0wmjv8j4i3` (`listing_id`),
  CONSTRAINT `FKqq3blbl2sf2yeed0wmjv8j4i3` FOREIGN KEY (`listing_id`) REFERENCES `barter_listings` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `barter_listings`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `barter_listings` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `category` enum('ACCESSORIES','BAGS','BOOKS','CLOTHING','DOCUMENTS','ELECTRONICS','EYEWEAR','JEWELRY','KEYS','OTHER','STATIONERY','WALLET','WATER_BOTTLE') NOT NULL,
  `contact_phone` varchar(30) DEFAULT NULL,
  `contact_preference` enum('BOTH','EMAIL','PHONE') NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `description` varchar(4000) NOT NULL,
  `location` varchar(200) DEFAULT NULL,
  `status` enum('ACTIVE','AGREED','CANCELLED','COMPLETED') NOT NULL,
  `title` varchar(200) NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `wants_category` enum('ACCESSORIES','BAGS','BOOKS','CLOTHING','DOCUMENTS','ELECTRONICS','EYEWEAR','JEWELRY','KEYS','OTHER','STATIONERY','WALLET','WATER_BOTTLE') NOT NULL,
  `wants_description` varchar(1000) NOT NULL,
  `owner_id` bigint NOT NULL,
  `item_condition` varchar(60) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FK8lcu48ixigeuwla9j4386wsx` (`owner_id`),
  CONSTRAINT `FK8lcu48ixigeuwla9j4386wsx` FOREIGN KEY (`owner_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `barter_offer_photos`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `barter_offer_photos` (
  `offer_id` bigint NOT NULL,
  `filename` varchar(100) NOT NULL,
  KEY `FKbpmvtg3ujejn36hx1iu23p9k` (`offer_id`),
  CONSTRAINT `FKbpmvtg3ujejn36hx1iu23p9k` FOREIGN KEY (`offer_id`) REFERENCES `barter_offers` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `barter_offers`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `barter_offers` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `offer_category` enum('ACCESSORIES','BAGS','BOOKS','CLOTHING','DOCUMENTS','ELECTRONICS','EYEWEAR','JEWELRY','KEYS','OTHER','STATIONERY','WALLET','WATER_BOTTLE') NOT NULL,
  `offer_description` varchar(4000) NOT NULL,
  `offer_title` varchar(200) NOT NULL,
  `offerer_confirmed_at` datetime(6) DEFAULT NULL,
  `owner_confirmed_at` datetime(6) DEFAULT NULL,
  `rejection_reason` enum('ANOTHER_OFFER_ACCEPTED','CONDITION_UNSATISFACTORY','ITEM_MISMATCH','NOT_INTERESTED','OTHER') DEFAULT NULL,
  `responded_at` datetime(6) DEFAULT NULL,
  `status` enum('ACCEPTED','PENDING','REJECTED','WITHDRAWN') NOT NULL,
  `listing_id` bigint NOT NULL,
  `offerer_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uq_offer_per_offerer_listing` (`offerer_id`,`listing_id`),
  KEY `FK8pu6qx6g2h36yfvbktmo13qt2` (`listing_id`),
  CONSTRAINT `FK8pu6qx6g2h36yfvbktmo13qt2` FOREIGN KEY (`listing_id`) REFERENCES `barter_listings` (`id`),
  CONSTRAINT `FKd7jv0cxx8ry5iu9ctfy4rcqdp` FOREIGN KEY (`offerer_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `bids`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `bids` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `amount` decimal(12,2) NOT NULL,
  `placed_at` datetime(6) NOT NULL,
  `auction_id` bigint NOT NULL,
  `bidder_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `ix_bids_auction_placed` (`auction_id`,`placed_at` DESC),
  KEY `FKmtrc6tnwawlpk1u2km6qnxbha` (`bidder_id`),
  CONSTRAINT `FKbm89m2gow82dotpnlcp7t3p5f` FOREIGN KEY (`auction_id`) REFERENCES `auctions` (`id`),
  CONSTRAINT `FKmtrc6tnwawlpk1u2km6qnxbha` FOREIGN KEY (`bidder_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=10 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `claim_answers`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `claim_answers` (
  `claim_id` bigint NOT NULL,
  `answer` varchar(1000) NOT NULL,
  `ord` int NOT NULL,
  PRIMARY KEY (`claim_id`,`ord`),
  CONSTRAINT `FKdxtevwbne5olhk7lvpk8w1y1a` FOREIGN KEY (`claim_id`) REFERENCES `claim_requests` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `claim_requests`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `claim_requests` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `rejection_reason` enum('ALREADY_RETURNED','ANSWERS_INCORRECT','INSUFFICIENT_DETAIL','NOT_THE_OWNER','OTHER') DEFAULT NULL,
  `responded_at` datetime(6) DEFAULT NULL,
  `status` enum('ACCEPTED','PENDING','REJECTED','WITHDRAWN') NOT NULL,
  `claimant_id` bigint NOT NULL,
  `found_report_id` bigint NOT NULL,
  `claimant_confirmed_at` datetime(6) DEFAULT NULL,
  `finder_confirmed_at` datetime(6) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FK79hq1h5fu85hormgcx0edyiub` (`found_report_id`),
  KEY `idx_claim_claimant` (`claimant_id`),
  CONSTRAINT `FK79hq1h5fu85hormgcx0edyiub` FOREIGN KEY (`found_report_id`) REFERENCES `lost_found_reports` (`id`),
  CONSTRAINT `FKsegar8qprh31tosddewj4niro` FOREIGN KEY (`claimant_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `login_audit_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `login_audit_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) NOT NULL,
  `email` varchar(200) NOT NULL,
  `ip_address` varchar(64) DEFAULT NULL,
  `reason` varchar(60) DEFAULT NULL,
  `success` bit(1) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `ix_loginaudit_email` (`email`),
  KEY `ix_loginaudit_created` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `lost_found_reports`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `lost_found_reports` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `category` enum('ACCESSORIES','BAGS','BOOKS','CLOTHING','DOCUMENTS','ELECTRONICS','EYEWEAR','JEWELRY','KEYS','OTHER','STATIONERY','WALLET','WATER_BOTTLE') NOT NULL,
  `contact_phone` varchar(30) DEFAULT NULL,
  `contact_preference` enum('BOTH','EMAIL','PHONE') NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `description` varchar(4000) NOT NULL,
  `item_date` datetime(6) NOT NULL,
  `location` varchar(200) NOT NULL,
  `responds_to_report_id` bigint DEFAULT NULL,
  `status` enum('ACTIVE','AWAITING_RECEIPT','CANCELLED','CLAIMED','EXPIRED','IN_AUCTION','RETURNED') NOT NULL,
  `title` varchar(200) NOT NULL,
  `type` enum('FOUND','LOST') NOT NULL,
  `updated_at` datetime(6) NOT NULL,
  `owner_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FK5y9thcmvlbfogcls0mf1xp8mw` (`owner_id`),
  CONSTRAINT `FK5y9thcmvlbfogcls0mf1xp8mw` FOREIGN KEY (`owner_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=23 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `moderation_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `moderation_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `admin_id` bigint NOT NULL,
  `admin_name` varchar(120) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `kind` enum('BLOCK_USER','DELETE_AUCTION','DELETE_BARTER','DELETE_REPORT','UNBLOCK_USER') NOT NULL,
  `reason` varchar(1000) DEFAULT NULL,
  `target_id` bigint NOT NULL,
  `target_label` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `ix_modlog_target` (`kind`,`target_id`),
  KEY `ix_modlog_admin` (`admin_id`),
  KEY `ix_modlog_created` (`created_at`)
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `notifications`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `notifications` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `body` varchar(1000) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `link` varchar(200) DEFAULT NULL,
  `is_read` bit(1) NOT NULL,
  `title` varchar(200) NOT NULL,
  `type` enum('ADMIN_ACCOUNT_BLOCKED','ADMIN_ACCOUNT_UNBLOCKED','ADMIN_CONTENT_REMOVED','AUCTION_COMPLETED','AUCTION_ENDED_FINDER','AUCTION_FORFEITED','AUCTION_NEW_BID','AUCTION_NO_BIDS','AUCTION_OUTBID','AUCTION_PAID','AUCTION_PAYMENT_CONFIRMED','AUCTION_PAYMENT_FAILED','AUCTION_PUBLISHED','AUCTION_WON','BARTER_OFFER_ACCEPTED','BARTER_OFFER_AUTO_REJECTED','BARTER_OFFER_REJECTED','BARTER_OFFER_SUBMITTED','BARTER_TRADE_COMPLETED','CLAIM_ACCEPTED','CLAIM_AUTO_REJECTED','CLAIM_REJECTED','CLAIM_SUBMITTED','CLAIM_WITHDRAWN','DIRECT_RESPONSE','HANDOVER_FAILED','HANDOVER_PENDING_CONFIRMATION','REPORT_CANCELLED','REPORT_EXPIRED','REPORT_RETURNED') NOT NULL,
  `recipient_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `ix_notifications_recipient_created` (`recipient_id`,`created_at` DESC),
  KEY `ix_notifications_recipient_read` (`recipient_id`,`is_read`),
  CONSTRAINT `FKqqnsjxlwleyjbxlmm213jaj3f` FOREIGN KEY (`recipient_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=46 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `password_reset_codes`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `password_reset_codes` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `attempts` int NOT NULL,
  `code_hash` varchar(64) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `expires_at` datetime(6) NOT NULL,
  `used_at` datetime(6) DEFAULT NULL,
  `verified_at` datetime(6) DEFAULT NULL,
  `user_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `ix_prc_user_created` (`user_id`,`created_at`),
  KEY `ix_prc_code_hash` (`code_hash`),
  CONSTRAINT `FKke97isexxbl8lf7yibo6q02ir` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=7 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `payment_audit_log`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `payment_audit_log` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `amount_pkr` decimal(12,2) DEFAULT NULL,
  `auction_id` bigint DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `from_status` varchar(30) DEFAULT NULL,
  `payment_id` bigint DEFAULT NULL,
  `reason` varchar(200) DEFAULT NULL,
  `stripe_intent_id` varchar(120) DEFAULT NULL,
  `to_status` varchar(30) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `ix_payaudit_payment` (`payment_id`),
  KEY `ix_payaudit_auction` (`auction_id`),
  KEY `ix_payaudit_created` (`created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `payments`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `payments` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `amount_pkr` decimal(12,2) NOT NULL,
  `amount_usd` decimal(12,2) NOT NULL,
  `completed_at` datetime(6) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `method` enum('CARD') NOT NULL,
  `status` enum('COMPLETED','FAILED','PENDING') NOT NULL,
  `stripe_charge_id` varchar(100) DEFAULT NULL,
  `stripe_payment_intent_id` varchar(100) DEFAULT NULL,
  `transaction_ref` varchar(40) NOT NULL,
  `auction_id` bigint NOT NULL,
  `payer_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKcxo4yksdqpis5i75t8s1snchj` (`auction_id`),
  KEY `FKrw6097avxrnm0ymrdxhlmsql8` (`payer_id`),
  CONSTRAINT `FKp10w7froriu08bhttaejigatt` FOREIGN KEY (`auction_id`) REFERENCES `auctions` (`id`),
  CONSTRAINT `FKrw6097avxrnm0ymrdxhlmsql8` FOREIGN KEY (`payer_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `report_photos`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `report_photos` (
  `report_id` bigint NOT NULL,
  `filename` varchar(100) NOT NULL,
  KEY `FKqcl26estf8xftfo9t3q2djvfq` (`report_id`),
  CONSTRAINT `FKqcl26estf8xftfo9t3q2djvfq` FOREIGN KEY (`report_id`) REFERENCES `lost_found_reports` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `report_verification_questions`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `report_verification_questions` (
  `report_id` bigint NOT NULL,
  `question` varchar(500) NOT NULL,
  KEY `FKhnbpfyemakjic3ledmam2i47e` (`report_id`),
  CONSTRAINT `FKhnbpfyemakjic3ledmam2i47e` FOREIGN KEY (`report_id`) REFERENCES `lost_found_reports` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
DROP TABLE IF EXISTS `users`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `users` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `account_status` enum('ACTIVE','BLOCKED') NOT NULL,
  `email` varchar(190) NOT NULL,
  `join_date` datetime(6) NOT NULL,
  `name` varchar(120) NOT NULL,
  `password_hash` varchar(100) NOT NULL,
  `role` enum('ADMIN','STUDENT') NOT NULL,
  `token_version` int NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK6dotkott2kjsp8vw4d0m25fb7` (`email`)
) ENGINE=InnoDB AUTO_INCREMENT=9 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

