declare module 'pdfmake/build/vfs_fonts.js' {
  const fonts: Record<string, string>;
  export default fonts;
}

declare module 'pdfmake/build/pdfmake.js' {
  type TextBlock = {
    text: string;
    fontSize?: number;
    bold?: boolean;
    color?: string;
    characterSpacing?: number;
    marginTop?: number;
    marginBottom?: number;
    headlineLevel?: number;
    alignment?: 'right';
    marginRight?: number;
  };
  type Rule = {
    canvas: { type: 'line'; x1: number; x2: number; y1: number; y2: number; lineWidth: number; lineColor: string }[];
  };
  export interface DocumentDefinition {
    pageSize: 'A4';
    pageMargins: [number, number, number, number];
    defaultStyle: { fontSize: number; lineHeight: number; color: string };
    content: (TextBlock | Rule)[];
    footer: (page: number, pages: number) => TextBlock | null;
    pageBreakBefore: (node: TextBlock, context: { getFollowingNodesOnPage(): unknown[] }) => boolean;
  }
  const pdf: {
    addVirtualFileSystem(fonts: Record<string, string>): void;
    createPdf(document: DocumentDefinition): { getBlob(): Promise<Blob> };
  };
  export default pdf;
}
