package com.fitness.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fitness.common.BusinessException;
import com.fitness.common.PageResult;
import com.fitness.common.ResultCode;
import com.fitness.entity.KnowledgeChunk;
import com.fitness.entity.KnowledgeDoc;
import com.fitness.mapper.KnowledgeChunkMapper;
import com.fitness.mapper.KnowledgeDocMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * 知识文档：只接收 md/txt/csv，解析纯文本后按段落切分为检索切片。
 */
@Service
@RequiredArgsConstructor
public class KnowledgeDocService {

    private static final Set<String> ALLOWED_EXT = Set.of(".md", ".txt", ".csv");
    private static final int MAX_BYTES = 2 * 1024 * 1024;
    private static final int CHUNK_SIZE = 600;

    private final KnowledgeDocMapper docMapper;
    private final KnowledgeChunkMapper chunkMapper;

    @Value("${fitness.upload.dir}")
    private String uploadDir;

    public PageResult<KnowledgeDoc> page(String keyword, String category, Integer status,
                                         long page, long pageSize) {
        LambdaQueryWrapper<KnowledgeDoc> w = new LambdaQueryWrapper<KnowledgeDoc>()
                .select(KnowledgeDoc::getId, KnowledgeDoc::getTitle, KnowledgeDoc::getCategory,
                        KnowledgeDoc::getFileUrl, KnowledgeDoc::getFileType, KnowledgeDoc::getFileSize,
                        KnowledgeDoc::getChunkCount, KnowledgeDoc::getStatus, KnowledgeDoc::getOwnerId,
                        KnowledgeDoc::getReviewDue, KnowledgeDoc::getVersion,
                        KnowledgeDoc::getCreateTime, KnowledgeDoc::getUpdateTime);
        if (StringUtils.hasText(keyword)) w.like(KnowledgeDoc::getTitle, keyword);
        if (StringUtils.hasText(category)) w.eq(KnowledgeDoc::getCategory, category);
        if (status != null) w.eq(KnowledgeDoc::getStatus, status);
        w.orderByDesc(KnowledgeDoc::getId);
        Page<KnowledgeDoc> result = docMapper.selectPage(new Page<>(page, pageSize), w);
        return PageResult.of(result.getRecords(), result.getTotal(), page, pageSize);
    }

    public KnowledgeDoc detail(Long id) {
        KnowledgeDoc doc = docMapper.selectById(id);
        if (doc == null) throw new BusinessException(ResultCode.NOT_FOUND, "文档不存在");
        return doc;
    }

    @Transactional
    public Long upload(MultipartFile file, String title, String category, Long editorId) {
        if (file == null || file.isEmpty()) throw new BusinessException(ResultCode.BAD_REQUEST, "文件为空");
        if (file.getSize() > MAX_BYTES) throw new BusinessException(ResultCode.BAD_REQUEST, "文件超过 2MB");
        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String ext = original.contains(".") ? original.substring(original.lastIndexOf(".")).toLowerCase(Locale.ROOT) : "";
        if (!ALLOWED_EXT.contains(ext)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "仅支持 md / txt / csv（PDF、Word 请先转文本）");
        }
        if (!StringUtils.hasText(title)) title = original;
        String text = decode(file);
        List<String> chunks = split(text);
        if (chunks.isEmpty()) throw new BusinessException(ResultCode.BAD_REQUEST, "文件内容为空");

        String fileUrl = saveFile(file, ext);

        KnowledgeDoc doc = new KnowledgeDoc();
        doc.setTitle(title.trim());
        doc.setCategory(StringUtils.hasText(category) ? category : "未分类");
        doc.setFileUrl(fileUrl);
        doc.setFileType(ext.substring(1));
        doc.setFileSize((int) file.getSize());
        doc.setContentText(text);
        doc.setChunkCount(chunks.size());
        doc.setStatus(0);
        doc.setVersion(1);
        doc.setCreateBy(editorId);
        doc.setCreateTime(LocalDateTime.now());
        docMapper.insert(doc);

        int no = 0;
        for (String piece : chunks) {
            no++;
            KnowledgeChunk c = new KnowledgeChunk();
            c.setSourceType(2);
            c.setSourceId(doc.getId());
            c.setChunkNo(no);
            c.setTitle(doc.getTitle() + " · 第" + no + "段");
            c.setContent(piece);
            c.setKeywords(null);
            c.setCharLen(piece.length());
            c.setStatus(0);
            chunkMapper.insert(c);
        }
        return doc.getId();
    }

    /** 发布/下架：2 发布，3 下架；同步切片 */
    @Transactional
    public void changeStatus(Long id, Integer status) {
        KnowledgeDoc doc = detail(id);
        doc.setStatus(status);
        docMapper.updateById(doc);
        int chunkStatus = status != null && status == 2 ? 1 : 0;
        List<KnowledgeChunk> chunks = chunkMapper.selectList(new LambdaQueryWrapper<KnowledgeChunk>()
                .eq(KnowledgeChunk::getSourceType, 2).eq(KnowledgeChunk::getSourceId, id));
        for (KnowledgeChunk c : chunks) {
            c.setStatus(chunkStatus);
            chunkMapper.updateById(c);
        }
    }

    @Transactional
    public void delete(Long id) {
        detail(id);
        chunkMapper.delete(new LambdaQueryWrapper<KnowledgeChunk>()
                .eq(KnowledgeChunk::getSourceType, 2).eq(KnowledgeChunk::getSourceId, id));
        docMapper.deleteById(id);
    }

    // ---------------------------------------------------------------- 内部
    private String decode(MultipartFile file) {
        try {
            byte[] bytes = file.getBytes();
            String utf8 = new String(bytes, StandardCharsets.UTF_8);
            long bad = utf8.chars().filter(ch -> ch == 0xFFFD).count();
            if (bad > Math.max(3, utf8.length() / 100)) {
                return new String(bytes, java.nio.charset.Charset.forName("GBK"));
            }
            return utf8;
        } catch (Exception e) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "文件读取失败");
        }
    }

    private String saveFile(MultipartFile file, String ext) {
        File dir = new File(uploadDir, "knowledge");
        if (!dir.exists() && !dir.mkdirs()) {
            throw new BusinessException(ResultCode.SERVER_ERROR, "无法创建上传目录");
        }
        String name = UUID.randomUUID().toString().replace("-", "") + ext;
        try {
            file.transferTo(new File(dir, name));
        } catch (Exception e) {
            throw new BusinessException(ResultCode.SERVER_ERROR, "文件保存失败");
        }
        return "/upload/knowledge/" + name;
    }

    static List<String> split(String text) {
        String normalized = text.replace("\r\n", "\n").replace("\r", "\n").trim();
        if (normalized.isEmpty()) return List.of();
        String[] paragraphs = normalized.split("\n{2,}");
        List<String> out = new ArrayList<>();
        StringBuilder buf = new StringBuilder();
        for (String p : paragraphs) {
            String para = p.trim();
            if (para.isEmpty()) continue;
            if (para.length() > CHUNK_SIZE) {
                if (buf.length() > 0) {
                    out.add(buf.toString());
                    buf.setLength(0);
                }
                for (int i = 0; i < para.length(); i += CHUNK_SIZE) {
                    out.add(para.substring(i, Math.min(para.length(), i + CHUNK_SIZE)));
                }
                continue;
            }
            if (buf.length() + para.length() + 1 > CHUNK_SIZE && buf.length() > 0) {
                out.add(buf.toString());
                buf.setLength(0);
            }
            if (buf.length() > 0) buf.append('\n');
            buf.append(para);
        }
        if (buf.length() > 0) out.add(buf.toString());
        return out.stream().filter(s -> !s.isBlank()).toList();
    }
}
