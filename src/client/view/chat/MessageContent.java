package client.view.chat;

import client.handler.FileMessageHandler;
import info.File_info;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 解析消息文本：区分纯文本、内联图片卡片与文件下载卡片。
 */
public final class MessageContent {
    public enum Kind {
        TEXT,
        IMAGE,
        FILE
    }

    private static final Pattern DOWNLOAD_PATTERN = Pattern.compile("\\[点击此处下载文件: ([0-9a-f-]+)\\]");
    private static final Pattern IMAGE_PATTERN = Pattern.compile("\\[图片ID:([0-9a-f-]+)\\]");
    private static final Pattern HEADER_PATTERN = Pattern.compile("^\\[(图片|文件)\\] (.+) \\((\\d+) 字节\\)$");

    public final Kind kind;
    public final String text;
    public final String fileId;
    public final String fileName;
    public final long fileSize;
    public final String description;
    public final boolean expired;

    private MessageContent(Kind kind, String text, String fileId, String fileName,
                           long fileSize, String description, boolean expired) {
        this.kind = kind;
        this.text = text;
        this.fileId = fileId;
        this.fileName = fileName;
        this.fileSize = fileSize;
        this.description = description;
        this.expired = expired;
    }

    public static MessageContent parse(String rawText) {
        if (rawText == null) {
            return new MessageContent(Kind.TEXT, "", null, null, 0L, null, false);
        }
        Matcher dlMatcher = DOWNLOAD_PATTERN.matcher(rawText);
        if (!dlMatcher.find()) {
            Matcher imgOnly = IMAGE_PATTERN.matcher(rawText);
            if (imgOnly.find()) {
                String id = imgOnly.group(1);
                File_info info = FileMessageHandler.getFileInfo(id);
                return new MessageContent(
                    Kind.IMAGE,
                    rawText,
                    id,
                    info != null ? info.getFileName() : "图片",
                    info != null ? info.getFileSize() : 0L,
                    info != null ? info.getFileDescription() : null,
                    info == null
                );
            }
            return new MessageContent(Kind.TEXT, rawText, null, null, 0L, null, false);
        }

        String id = dlMatcher.group(1);
        boolean isImage = IMAGE_PATTERN.matcher(rawText).find();

        String parsedName = isImage ? "图片" : "文件";
        long parsedSize = 0L;
        String firstLine = rawText.split("\\R", 2)[0];
        Matcher hdr = HEADER_PATTERN.matcher(firstLine);
        if (hdr.matches()) {
            if ("图片".equals(hdr.group(1))) {
                isImage = true;
            }
            parsedName = hdr.group(2);
            try {
                parsedSize = Long.parseLong(hdr.group(3));
            } catch (NumberFormatException ignored) {
            }
        }

        File_info info = FileMessageHandler.getFileInfo(id);
        boolean expired = (info == null);
        if (info != null) {
            if (info.getFileName() != null && !info.getFileName().isEmpty()) {
                parsedName = info.getFileName();
            }
            parsedSize = info.getFileSize();
            if (info.isImage()) {
                isImage = true;
            }
        }

        return new MessageContent(
            isImage ? Kind.IMAGE : Kind.FILE,
            rawText,
            id,
            parsedName,
            parsedSize,
            info != null ? info.getFileDescription() : null,
            expired
        );
    }
}
