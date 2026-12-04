import { parseBlocks } from './content-blocks';

describe('parseBlocks', () => {
  it('convierte markdown en títulos, listas, párrafos y código', () => {
    const md = ['# Título', '', 'Primera línea', 'segunda línea', '', '- uno', '* dos', '', '```', 'const a = 1;', '```'].join(
      '\n',
    );

    expect(parseBlocks(md, true)).toEqual([
      { type: 'h1', text: 'Título' },
      { type: 'p', text: 'Primera línea segunda línea' },
      { type: 'li', text: 'uno' },
      { type: 'li', text: 'dos' },
      { type: 'code', text: 'const a = 1;' },
    ]);
  });

  it('soporta h2 y h3 y cierra un bloque de código sin terminar', () => {
    const blocks = parseBlocks('## Dos\n### Tres\n```\nsin cerrar', true);

    expect(blocks.map((b) => b.type)).toEqual(['h2', 'h3', 'code']);
    expect(blocks[2].text).toBe('sin cerrar');
  });

  it('no interpreta HTML: lo conserva como texto', () => {
    const blocks = parseBlocks('<script>alert(1)</script>', true);

    expect(blocks).toEqual([{ type: 'p', text: '<script>alert(1)</script>' }]);
  });

  it('en texto plano separa párrafos por líneas en blanco', () => {
    const blocks = parseBlocks('uno\ndos\n\n\ntres', false);

    expect(blocks).toEqual([
      { type: 'p', text: 'uno\ndos' },
      { type: 'p', text: 'tres' },
    ]);
  });

  it('devuelve lista vacía con contenido vacío', () => {
    expect(parseBlocks('', true)).toEqual([]);
    expect(parseBlocks('  \n ', false)).toEqual([]);
  });
});
