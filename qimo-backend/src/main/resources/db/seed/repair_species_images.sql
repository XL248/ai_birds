-- 物种主图修复补丁（幂等，可反复执行）
--
-- 背景：bird_full.sql 里部分物种的 image_url 为空，另有若干条指向早期扁平目录的
-- 手拍图（/image/0031.jpeg、/image/rj_shuiqu.jpg、/image/ye1.gif 等），
-- 这些文件名与物种对不上（例如 magpie 指向的 0031.jpeg 实际是红隼）。
-- 组员后来按 slug 建了 public/image/species/<slug>/ 目录，每个目录都有 1~4 张
-- 正片，并已全部写入 bird_photo 表，所以直接用 bird_photo 的封面回填即可。
--
-- 执行时机：BirdCatalogSchemaInitializer 在种子导入之后、以及「已有数据跳过种子」
-- 分支里各执行一次；已经修好的库再跑一遍是 0 行受影响，不会覆盖后台
-- 「替换主图」写入的自定义 URL（那些既不是空值也不匹配下面的老路径规则）。

UPDATE bird_species s
SET s.image_url = (
    SELECT p.image_url
    FROM bird_photo p
    WHERE p.species_id = s.id
    ORDER BY p.is_cover DESC, p.sort_order ASC, p.id ASC
    LIMIT 1
)
WHERE (
        s.image_url IS NULL
        OR s.image_url = ''
        OR s.image_url REGEXP '^/image/([0-9]+)\\.(jpe?g|png|gif)$'
        OR s.image_url REGEXP '^/image/rj_[^/]+\\.(jpe?g|png)$'
        OR s.image_url LIKE '/image/ye%'
        OR s.image_url LIKE '%屏幕截图%'
      )
  AND EXISTS (
        SELECT 1 FROM bird_photo p2 WHERE p2.species_id = s.id
      );
