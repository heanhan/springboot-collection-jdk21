package com.example.spring.ai.knowledge;

import com.example.spring.ai.model.bo.KnowledgeChunk;
import com.example.spring.ai.model.bo.KnowledgeDocument;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 面向中文学习示例的轻量文本切分器。
 * 优先在段落和句末标点处切分，超过最大长度时才强制截断。
 */
@Component
public class TextChunker
{
    private static final int DEFAULT_MAX_CHARS = 800;
    private static final int DEFAULT_OVERLAP_CHARS = 100;
    private static final int MIN_CHUNK_CHARS = 200;

    private final int maxChars;
    private final int overlapChars;

    public TextChunker()
    {
        this(DEFAULT_MAX_CHARS, DEFAULT_OVERLAP_CHARS);
    }

    public TextChunker(int maxChars, int overlapChars)
    {
        if (maxChars <= 0 || overlapChars < 0 || overlapChars >= maxChars)
        {
            throw new IllegalArgumentException("maxChars 必须大于 0，overlapChars 必须在 [0, maxChars) 内");
        }
        this.maxChars = maxChars;
        this.overlapChars = overlapChars;
    }

    public List<KnowledgeChunk> split(KnowledgeDocument document)
    {
        String content = document.getContent().trim();
        List<KnowledgeChunk> chunks = new ArrayList<KnowledgeChunk>();
        if (content.isEmpty())
        {
            return chunks;
        }

        int start = 0;
        int chunkIndex = 0;
        while (start < content.length())
        {
            int end = Math.min(start + maxChars, content.length());
            if (end < content.length())
            {
                int boundary = findBoundary(content, start, end);
                if (boundary > start)
                {
                    end = boundary;
                }
            }

            String chunkContent = content.substring(start, end).trim();
            if (!chunkContent.isEmpty())
            {
                KnowledgeChunk chunk = new KnowledgeChunk();
                chunk.setId(document.getId() + "-" + chunkIndex);
                chunk.setDocumentId(document.getId());
                chunk.setChunkIndex(chunkIndex);
                chunk.setContent(chunkContent);
                chunks.add(chunk);
                chunkIndex++;
            }

            if (end >= content.length())
            {
                break;
            }
            start = Math.max(end - overlapChars, start + 1);
        }
        return chunks;
    }

    private int findBoundary(String content, int start, int end)
    {
        int lowerBound = Math.min(start + MIN_CHUNK_CHARS, end);
        for (int index = end - 1; index >= lowerBound; index--)
        {
            char current = content.charAt(index);
            if (current == '\n' || current == '。' || current == '！' || current == '？'
                    || current == ';' || current == '；')
            {
                return index + 1;
            }
        }
        return end;
    }
}
