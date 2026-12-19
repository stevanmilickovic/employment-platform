---
name: employment-astro-frontend
description: Build or review the employment platform Astro frontend using atomic design, shared design tokens, custom-styled accessible controls, and reduced-motion-aware interaction feedback.
---

# Employment platform frontend

## Composition

- Look for an existing component and its states before creating a new one.
- Put individual controls and primitives in `frontend/src/components/atoms`. Compose related controls into molecules and reusable sections into organisms. Use `src/layouts` for templates and `src/pages` for route-specific composition.
- Keep Astro components and scoped CSS as the default. Use a small Astro client script when behavior requires it. Add a client framework only when there is a concrete need.
- Keep page-specific logic in its route or feature. Promote components when they have a clear reusable responsibility.

## Visual language

- Use `frontend/src/styles/theme.css` for color, radius, and motion tokens. The main color is a soft sky blue. The accent moves one third around the hue wheel in the negative direction and increases HSV value. The light shade reduces saturation and increases value. The dark shade retains the main hue and saturation at about 28% HSV value.
- Use the dark shade for text on pale and saturated surfaces. Keep neutral surface and semantic feedback colors distinct from the brand palette. Verify contrast for text, boundaries, and focus indicators.
- Use generous rounding for cards and fields, pill shapes for buttons, and consistent spacing. Keep layouts readable and usable at narrow widths.

## Controls and feedback

- Give every visible control a shared, intentional appearance, including text fields, checkboxes, radio buttons, selects, and file controls. Use semantic HTML inside components to preserve keyboard operation, form submission, validation, and accessible names.
- Give interactive components clear hover, focus-visible, active, checked, disabled, and invalid states where applicable. Pair inputs with visible labels and associate help and errors with their controls.
- Animate meaningful changes using the shared motion tokens. Include press feedback, control state changes, page transitions where supported, and entry feedback for confirmations. Keep confirmation text available to assistive technology, and preserve it with reduced motion enabled.
- Honor `prefers-reduced-motion`. Keep motion brief and avoid moving content during reading or typing.
- Preview new components in context and check keyboard operation, narrow layouts, and reduced motion. Run Astro check and build from `frontend`.

## Administration

- Keep the shared navigation centered and place the language control at the top right. Translate interface text into English and Serbian Latin, preserve the selected language during navigation, and set the document language. Display user-supplied names and content as entered.
- Use connected sidebar buttons and a roomy table panel with filters at the top, supported creation actions on the right, and pagination at the bottom. Default admin lists to newest first and apply the chosen sort on the server before paging. Give Catalogs a pill filter for All and each type.
- Use modal dialogs for creation and edits. Provide clear confirmation and cancellation, preserve keyboard focus, and show failures before closing.
- For links to simple reference records, provide a searchable picker with server-side pages of 20 where the API supports paging. Include Add new inside that picker when creation is supported. Open a nested creation dialog, select the saved result, and retain unsaved parent form values.
- Keep administration data and mutations behind the authenticated admin APIs. Verify the role before mounting the workspace and handle expired sessions.
