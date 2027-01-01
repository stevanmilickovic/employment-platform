declare module 'pdfmake/build/vfs_fonts.js' {
  const fonts: Record<string, string>;
  export default fonts;
}

declare module 'pdfmake/build/pdfmake.js' {
  const pdf: {
    addVirtualFileSystem(fonts: Record<string, string>): void;
    createPdf(document: { defaultStyle: { fontSize: number; lineHeight: number }; content: { text: string }[] }): {
      getBlob(): Promise<Blob>;
    };
  };
  export default pdf;
}
