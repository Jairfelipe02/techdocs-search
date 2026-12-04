export type BlockType = 'h1' | 'h2' | 'h3' | 'p' | 'li' | 'code';

export interface ContentBlock {
  type: BlockType;
  text: string;
}

const FENCE = '```';
const HEADING = /^(#{1,3})\s+(.*)$/;
const LIST_ITEM = /^\s*[-*]\s+(.*)$/;

/**
 * Convierte el contenido en bloques estructurados (títulos, párrafos, listas, código).
 * Produce datos y no HTML, de modo que la plantilla renderiza el texto escapado.
 */
export function parseBlocks(content: string, markdown: boolean): ContentBlock[] {
  return markdown ? parseMarkdown(content) : parseParagraphs(content);
}

function parseParagraphs(content: string): ContentBlock[] {
  return content
    .split(/\n{2,}/)
    .map((part) => part.trim())
    .filter((part) => part.length > 0)
    .map((text) => ({ type: 'p' as const, text }));
}

function parseMarkdown(content: string): ContentBlock[] {
  const blocks: ContentBlock[] = [];
  let paragraph: string[] = [];
  let code: string[] | null = null;

  const flushParagraph = (): void => {
    if (paragraph.length > 0) {
      blocks.push({ type: 'p', text: paragraph.join(' ') });
      paragraph = [];
    }
  };

  for (const line of content.split('\n')) {
    if (line.trim().startsWith(FENCE)) {
      if (code) {
        blocks.push({ type: 'code', text: code.join('\n') });
        code = null;
      } else {
        flushParagraph();
        code = [];
      }
    } else if (code) {
      code.push(line);
    } else {
      consumeLine(line, blocks, paragraph, flushParagraph);
    }
  }
  if (code) {
    blocks.push({ type: 'code', text: code.join('\n') });
  }
  flushParagraph();
  return blocks;
}

function consumeLine(line: string, blocks: ContentBlock[], paragraph: string[], flush: () => void): void {
  const heading = HEADING.exec(line);
  const item = LIST_ITEM.exec(line);
  if (heading) {
    flush();
    blocks.push({ type: `h${heading[1].length}` as BlockType, text: heading[2].trim() });
  } else if (item) {
    flush();
    blocks.push({ type: 'li', text: item[1].trim() });
  } else if (line.trim() === '') {
    flush();
  } else {
    paragraph.push(line.trim());
  }
}
