-- chat_message 表新增 attachments 字段, 存储多模态附件
ALTER TABLE chat_message
  ADD COLUMN attachments TEXT NULL COMMENT '附件 JSON 数组 [{type,url}]' AFTER content;
