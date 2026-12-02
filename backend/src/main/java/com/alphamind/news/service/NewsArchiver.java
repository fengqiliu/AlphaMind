package com.alphamind.news.service;

/**
 * 真实抓到新闻后的旁路存档出口。由 {@code archive.ArchiveService} 实现，
 * 使 news 包不依赖 archive 包（archive 依赖 news 的数据类型，反过来会形成包循环）。
 */
public interface NewsArchiver {
    /** 存档一次真实抓取的快照，返回新写入的条数。 */
    int archiveNews(NewsSnapshot snapshot);
}
