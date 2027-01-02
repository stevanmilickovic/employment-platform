function setAttachment(root: Document, file: File) {
  const input = root.querySelector<HTMLInputElement>('#quick-application input[name=cv]');
  if (!input) return;
  const transfer = new DataTransfer();
  transfer.items.add(file);
  input.files = transfer.files;
  input.dispatchEvent(new Event('change', { bubbles: true }));
}

export async function attachCv(form: HTMLFormElement) {
  const [{ default: pdf }, { default: fonts }] = await Promise.all([
    import('pdfmake/build/pdfmake.js'), import('pdfmake/build/vfs_fonts.js'),
  ]);
  pdf.addVirtualFileSystem(fonts);
  const text = (id: string) => document.getElementById('preview-' + id)?.textContent?.trim() || '';
  const content: Array<{ text: string; bold?: boolean; color?: string; fontSize?: number; marginTop?: number }> = [
    { text: 'POSLOVI STAR', bold: true, color: '#126187' },
    { text: text('name'), fontSize: 23, bold: true, marginTop: 12 },
    { text: text('role'), fontSize: 15 },
    { text: text('contact'), marginTop: 5 },
  ];
  for (const section of document.querySelectorAll('#cv-preview .preview-section:not([hidden])')) {
    content.push({ text: section.querySelector('h3')!.textContent!, bold: true, color: '#126187', marginTop: 18 },
      { text: section.querySelector('p')!.textContent! });
  }
  const blob = await pdf.createPdf({ defaultStyle: { fontSize: 11, lineHeight: 1.25 }, content }).getBlob();
  if (!form.isConnected) return;
  const file = new File([blob], 'CV.pdf', { type: 'application/pdf' });
  const dialog = form.closest('dialog');
  if (dialog) {
    if (dialog.open) {
      setAttachment(document, file);
      dialog.close();
    }
    return;
  }
  const { navigate } = await import('astro:transitions/client');
  const attach = (event: import('astro:transitions/client').TransitionBeforeSwapEvent) =>
    setAttachment(event.newDocument, file);
  document.addEventListener('astro:before-swap', attach, { once: true });
  try {
    await navigate('/fast-application');
  } finally {
    document.removeEventListener('astro:before-swap', attach);
  }
}
