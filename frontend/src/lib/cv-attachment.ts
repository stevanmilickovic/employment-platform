import type { DocumentDefinition } from 'pdfmake/build/pdfmake.js';

function setAttachment(root: Document, file: File) {
  const input = root.querySelector<HTMLInputElement>('#quick-application input[name=cv]');
  if (!input) return;
  const transfer = new DataTransfer();
  transfer.items.add(file);
  input.files = transfer.files;
  input.dispatchEvent(new Event('change', { bubbles: true }));
}

function cvDocument(preview: HTMLElement): DocumentDefinition {
  const text = (selector: string) => preview.querySelector(selector)?.textContent?.trim() ?? '';
  const ink = '#192e43';
  const accent = '#1266a4';
  const muted = '#50647a';
  const content: DocumentDefinition['content'] = [
    { text: text('#preview-name'), fontSize: 28, bold: true, color: ink },
  ];
  const role = text('#preview-role');
  const contact = text('#preview-contact');
  if (role) content.push({ text: role, fontSize: 15, color: accent, marginTop: 2 });
  if (contact) content.push({ text: contact, fontSize: 10, color: muted, marginTop: 8 });
  const margin = 48;
  const width = 595.28 - 2 * margin; // A4 width in points, excluding the side margins.
  content.push({ canvas: [{ type: 'line', x1: 0, x2: width, y1: 15, y2: 15, lineWidth: 1.5, lineColor: accent }] });

  for (const section of preview.querySelectorAll('.preview-section:not([hidden])')) {
    content.push({
      text: section.querySelector('h3')!.textContent!.toUpperCase(), headlineLevel: 1,
      color: accent, bold: true, fontSize: 10, characterSpacing: 1.2, marginTop: 19, marginBottom: 5,
    }, { text: section.querySelector('p')!.textContent! });
  }

  const credit = text('footer');
  return {
    pageSize: 'A4', pageMargins: [margin, 42, margin, 54],
    defaultStyle: { fontSize: 11, lineHeight: 1.26, color: ink },
    content,
    pageBreakBefore: (node, context) => node.headlineLevel === 1 && !context.getFollowingNodesOnPage().length,
    footer: (page, pages) => page === pages
      ? { text: credit, fontSize: 8, color: muted, alignment: 'right', marginRight: margin, marginTop: 14 }
      : null,
  };
}

export async function exportCv(form: HTMLFormElement, download: boolean) {
  const definition = cvDocument(document.querySelector<HTMLElement>('#cv-preview')!);
  const [{ default: pdf }, { default: fonts }] = await Promise.all([
    import('pdfmake/build/pdfmake.js'), import('pdfmake/build/vfs_fonts.js'),
  ]);
  pdf.addVirtualFileSystem(fonts);
  const blob = await pdf.createPdf(definition).getBlob();
  if (!form.isConnected) return;
  const file = new File([blob], 'CV.pdf', { type: 'application/pdf' });
  if (download) {
    const link = document.createElement('a');
    link.href = URL.createObjectURL(file);
    link.download = file.name;
    link.click();
    setTimeout(() => URL.revokeObjectURL(link.href), 30000);
    return;
  }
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
