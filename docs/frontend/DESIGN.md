---
name: "SOLEVA — Verdant homepage and shared glass navbar"
description: "Homepage-scoped Verdant content below the preserved hero, with one shared floating glass navbar across storefront routes."
colors:
  paper: "#fdfdfb"
  ink: "#201b1b"
  muted: "#686560"
  tone: "#67645e"
  olive: "#262e1a"
  olive-hover: "#1f2516"
  olive-soft: "#e5e9df"
  orbit: "#748467"
  line: "rgb(32 27 27 / 9%)"
  focus: "#1746e0"
  glass: "rgb(255 255 255 / 44%)"
  glass-edge: "rgb(255 255 255 / 68%)"
  white: "#ffffff"
  light-hover: "#eeeee9"
  process-ground: "#f3f2eb"
  collection-ground: "#efefe8"
  product-ground: "#f1f1ed"
  footer-ground: "#282c2a"
  header-glass: "rgb(244 244 244 / 84%)"
  header-edge: "rgb(255 255 255 / 65%)"
  header-ink: "#202020"
  header-link: "#3b3b3b"
  header-link-active: "#111111"
  header-link-hover: "rgb(255 255 255 / 40%)"
  header-icon-hover: "rgb(0 0 0 / 7%)"
  header-cart: "#202020"
  header-cart-hover: "#3b3b3b"
  header-submenu: "rgb(248 248 248 / 97%)"
  header-submenu-edge: "rgb(255 255 255 / 85%)"
  footer-glass: "rgb(255 255 255 / 16%)"
  footer-edge: "rgb(255 255 255 / 28%)"
  footer-link: "rgb(255 255 255 / 96%)"
typography:
  display:
    fontFamily: "'Soleva Inter', 'Manrope Variable', sans-serif"
    fontSize: "clamp(38px, 6vw, 86px)"
    fontWeight: 600
    lineHeight: 1.16
    letterSpacing: "-.035em"
  headline:
    fontFamily: "'Soleva Inter', 'Manrope Variable', sans-serif"
    fontSize: "clamp(36px, 5.45vw, 78px)"
    fontWeight: 700
    lineHeight: 1.06
    letterSpacing: "-.035em"
  body:
    fontFamily: "'Soleva Inter', 'Manrope Variable', sans-serif"
    fontSize: "15px"
    lineHeight: 1.8
  label:
    fontFamily: "'Soleva Inter', 'Manrope Variable', sans-serif"
    fontSize: "13px"
    fontWeight: 500
    letterSpacing: ".035em"
  body-small:
    fontFamily: "'Soleva Inter', 'Manrope Variable', sans-serif"
    fontSize: "14px"
    lineHeight: 1.625
  body-base:
    fontFamily: "'Soleva Inter', 'Manrope Variable', sans-serif"
    fontSize: "16px"
    lineHeight: 1.625
  metadata:
    fontFamily: "'Soleva Inter', 'Manrope Variable', sans-serif"
    fontSize: "12px"
    lineHeight: "16px"
  category-label:
    fontFamily: "'Soleva Inter', 'Manrope Variable', sans-serif"
    fontSize: "10px"
    fontWeight: 500
    letterSpacing: ".08em"
  compact-action-label:
    fontFamily: "'Soleva Inter', 'Manrope Variable', sans-serif"
    fontSize: "11px"
    fontWeight: 500
    letterSpacing: ".035em"
  faq-question:
    fontFamily: "'Soleva Inter', 'Manrope Variable', sans-serif"
    fontSize: "16px"
    fontWeight: 600
    lineHeight: 1.55
  header-label:
    fontFamily: "'Manrope Variable', 'Manrope', Arial, sans-serif"
    fontSize: "12px"
    fontWeight: 500
    lineHeight: 1.5
  header-logo:
    fontFamily: "'Manrope Variable', 'Manrope', Arial, sans-serif"
    fontSize: "21px"
    fontWeight: 800
    lineHeight: 1
    letterSpacing: "-.025em"
rounded:
  action: "20px"
  faq: "24px"
  product: "28px"
  glass-card: "32px"
  footer-panel: "32px"
  footer-panel-mobile: "28px"
  header: "30px"
  header-mobile: "28px"
  header-submenu: "22px"
  header-cart: "24px"
  circle: "50%"
spacing:
  card-gap: "24px"
  mobile-gutter: "24px"
  desktop-gutter: "48px"
  section-mobile: "96px"
  section-desktop: "112px"
components:
  button-primary:
    backgroundColor: "{colors.olive}"
    textColor: "{colors.white}"
    typography: "{typography.label}"
    rounded: "{rounded.action}"
    padding: "17px 26px"
  button-primary-hover:
    backgroundColor: "{colors.olive-hover}"
  button-light:
    backgroundColor: "{colors.white}"
    textColor: "{colors.ink}"
    typography: "{typography.label}"
    rounded: "{rounded.action}"
    padding: "17px 26px"
  button-light-hover:
    backgroundColor: "{colors.light-hover}"
  button-outline:
    backgroundColor: "transparent"
    textColor: "{colors.ink}"
    typography: "{typography.label}"
    rounded: "{rounded.action}"
    padding: "17px 26px"
  carousel-control:
    backgroundColor: "{colors.ink}"
    textColor: "{colors.white}"
    rounded: "{rounded.circle}"
    height: "44px"
    width: "44px"
  collection-card:
    backgroundColor: "{colors.glass}"
    textColor: "{colors.ink}"
    rounded: "{rounded.glass-card}"
    padding: "38px 28px"
  product-card:
    backgroundColor: "{colors.paper}"
    textColor: "{colors.ink}"
    rounded: "{rounded.product}"
    width: "calc((100% - 48px) / 3)"
  faq-card:
    backgroundColor: "{colors.paper}"
    textColor: "{colors.ink}"
    rounded: "{rounded.faq}"
  store-navbar:
    backgroundColor: "{colors.header-glass}"
    textColor: "{colors.header-ink}"
    rounded: "{rounded.header}"
    height: "56px"
    padding: "8px 12px 8px 24px"
  store-navbar-mobile:
    rounded: "{rounded.header-mobile}"
    height: "52px"
    padding: "6px 8px"
  store-cart:
    backgroundColor: "{colors.header-cart}"
    textColor: "{colors.white}"
    rounded: "{rounded.header-cart}"
    height: "48px"
    padding: "0 19px"
  footer-panel:
    backgroundColor: "{colors.footer-glass}"
    textColor: "{colors.white}"
    rounded: "{rounded.footer-panel}"
    padding: "38px 40px 26px"
---

# Design System: SOLEVA — Verdant homepage and shared glass navbar

## Overview

**Creative North Star: "Verdant, translated for SOLEVA"**

The user selected Verdant's visual and motion language for the homepage below SOLEVA's existing cinematic shoe hero. Warm paper, oversized Inter typography, olive accents, circular shoe photographs and translucent rounded cards give the replacement sections their character. Content stays Vietnamese and uses SOLEVA's existing shoe imagery and demonstration catalogue.

This system has two explicit scopes. Verdant content tokens apply inside `.soleva-verdant` below the homepage hero. The shared floating glass navbar applies through `.site-header.store-glass-header` on every storefront route, including products, cart, checkout and account. This continuous capsule replaces the former separate homepage islands at the user's request. The retained `CinematicIntro`, carousel hook, slides and media keep their existing Manrope typography and GSAP motion. Other storefront content and the admin navigation retain their existing systems. React, Vite, TypeScript, React Router and Tailwind CSS remain the application stack; Next.js is excluded by the user's instruction.

**Key Characteristics:**

- Oversized, tightly tracked headings with muted second lines.
- Warm paper and olive paired with real shoe photography.
- Glass cards, circular image orbits and generous rounded actions.
- Slow ambient movement, staggered reveals and per-letter link rollovers.
- An unchanged cinematic hero followed by six SOLEVA content sections.
- One continuous frosted floating navbar shared by all storefront routes.

## Colors

The palette is warm and quiet, with olive used for actions and pale translucent layers over photography. Frontmatter values are extracted from the homepage and shared-header stylesheets. Header-prefixed colors apply across storefront navigation; the other content palette remains homepage-scoped.

### Primary

- **Olive:** primary shopping links, selection background and collection icons; its darker sibling supplies the primary hover state.
- **Soft Olive:** circular collection icon backing and the expanded FAQ chevron.
- **Orbit Green:** process orbit markers and the FAQ's active accent line.

### Neutral

- **Paper / White:** page ground, alternating product and FAQ sections, light shopping actions and cart text.
- **Ink:** headings, primary text and carousel controls.
- **Muted / Tone:** descriptive copy and the deliberately subdued second line of major headings.
- **Line:** low-contrast separators and outlined controls.
- **Glass / Glass Edge:** collection surfaces and light perimeter strokes.
- **Process / Collection / Product Grounds:** the existing pale section and product-image backings.
- **Footer Ground:** dark photographic fallback behind the closing section.
- **Focus Blue:** the visible keyboard outline inside the post-hero system.
- **Header Glass / Edge / Ink / Link:** neutral white-gray frosted glass, black navigation and a black cart button with white text. Header hover, focus, submenu and count states remain monochrome.
- **Header Cart / Cart Hover:** the darker green cart action and its hover state.
- **Header Submenu / Edge:** the nearly opaque pale dropdown surface and perimeter.
- **Footer Glass / Edge / Link:** the inset photographic footer panel, its all-around border and near-white navigation labels.

**The Two Scopes Rule.** Header-prefixed tokens and the shared navbar apply to every storefront route. Verdant content tokens remain scoped to the homepage, and admin navigation remains independent.

## Typography

**Display and Body Font:** locally hosted Inter, registered as `Soleva Inter`, with `Manrope Variable` and `sans-serif` fallbacks. Five normal-style font files provide weights (300–700) at `/fonts/soleva-verdant/inter-1.ttf` through `inter-5.ttf`. The stylesheet uses `font-display: swap`. Statement emphasis uses weight (300) and CSS italic; no separate italic face is registered.

**Character:** large, compact headlines carry the page while small, airy descriptions keep supporting information quiet. The preserved hero retains its own Manrope typography. The shared header also inherits the existing store stack (`Manrope Variable`, `Manrope`, Arial, sans-serif); it does not inherit homepage Inter.

- **Display:** the statement uses the frontmatter display role; select words become light italic with the observed statement accent (`#5a5751`).
- **Headline:** shared section headings use the headline role and balanced wrapping.
- **Titles:** process titles are (22px, 700); product names are (23px, 600); collection titles are (27px) and become (31px) at the `md` layout.
- **Body:** section descriptions use the body role. Card copy uses (15px) with Tailwind's relaxed line height; FAQ answers use (15px, 1.85).
- **Label:** shopping links use uppercase with the label role; the marquee's introductory label uses (12px, 600, .24em).
- **Small body and metadata:** the existing small body step is (14px), metadata is (12px), product category labels are (10px), and compact shopping links use (11px). These are distinct implemented roles, not a new universal scale. Footer CTA copy uses the base body step (16px).
- **Header:** navigation and cart labels use (12px); the logo uses (21px, 800), becoming (19px) below (900px) and (18px) below (374px).
- **Rollover text:** both the clipped letter frame and its glyph spans use line height (1.45), with frame height (1.45em), so Vietnamese marks and descenders stay visible.

On widths at or below (767px), headings become `clamp(35px, 7.5vw, 52px)` with line height (1.1), and the statement becomes `clamp(35px, 7.5vw, 55px)` with line height (1.2). Product headings have their own narrower clamp; at or below (374px), the statement is (33px) and product heading (29px). Section descriptions reduce to (14px).

## Layout

The main container is `min(100% - 96px, 1200px)`, centered. At or below (767px), it becomes `calc(100% - 48px)`. Main content sections use Tailwind vertical padding (96px), rising to (112px) at `md`. The statement has its own wider container (1390px maximum) and generous vertical spacing.

The six post-hero sections are: marquee and statement; four process cards; a horizontal product carousel; six collection cards; FAQ; and a photographic closing CTA with its own glass footer. Process cards progress from one to two to four columns (`sm`, `lg`). Collection cards progress from one to two to three columns. FAQ content is centered at Tailwind `max-w-4xl`.

The product rail is bounded to (100%) of its existing container, whose maximum is (1200px); it has zero margin and no negative edge extension. At desktop widths, four cards fill the rail with `calc((100% - 72px) / 4)` sizing and a (24px) gap. From (640px–1023px), cards use `calc((100% - 24px) / 2)` for the two-card layout. At or below (767px), the gap is (16px); at or below (639px), cards use `min(310px, calc(100% - 28px))`, showing one card plus a peek. Keep the scrollbar hidden and the rail bounded; scroll snapping is removed so automatic movement stays continuous.

The shared storefront navbar is a centered fixed capsule, width `min(calc(100% - 48px), 1280px)`, top inset (12px), height (56px). Below (900px), width is `calc(100% - 32px)` and height (52px); below (374px), side gaps shrink to (12px). Non-home storefront shells reserve (84px), reduced to (80px) on mobile. The home hero remains beneath the overlay. Admin navigation is independent.

## Elevation & Depth

Depth combines low-opacity borders, soft shadows, photographic washes and backdrop blur. Process cards use a paper surface at (50% opacity) and (16px) blur; collection cards use the glass token and (18px) blur. Both use the shared shadow `0 12px 40px rgb(32 38 26 / 4%)`. Collection hover raises the card (-6px), increases the white surface to (64% opacity), and uses `0 22px 46px rgb(32 38 26 / 8%)`.

The closing glass footer is an inset centered panel over a darkened full-bleed shoe campaign image. It uses white at (16% opacity), (28px) backdrop blur, an all-around white border at (28% opacity), and shadow `0 18px 50px rgb(9 16 13 / 16%)`. The shared navbar uses (24px) blur with (0%) saturation and shadow `0 8px 28px rgb(0 0 0 / 12%), inset 0 1px 0 rgb(255 255 255 / 60%)`. Primary action hover uses `0 8px 22px rgb(38 46 26 / 15%)`. These exact effects and motion values are also recorded in the sidecar extensions.

## Shapes

Buttons use the action radius. Process and collection cards use the glass-card radius; product cards and FAQ surfaces have their own slightly tighter radii. The shared navbar uses (30px) outer rounding on desktop and (28px) below (900px), with a (24px) cart action and (22px) dropdown. The inset footer rounds all four corners (32px), tightening to (28px) at or below (767px). Its width is `min(calc(100% - 48px), 1280px)`, bottom margin (24px), and padding (38px 40px 26px). On mobile its width becomes `calc(100% - 32px)`, bottom margin (16px), and padding (30px 24px 22px). Do not reintroduce viewport-scaled horizontal footer padding.

Circular photography is a defining process pattern: the orbit measures (176px) with a (142px) photo, reducing to (164px) / (132px) in the intermediate process-card range (768px–1100px). Thin dotted, dashed or double circular tracks surround the photos. Collection icons sit in (48px) circles. Product swatches are (13px) circles sourced from catalogue color data.

## Components

### Buttons and navigation

Shopping links have a minimum height (54px), inline arrow, uppercase label and a (16px) content gap. The main variant is olive; the light variant is used over the photographic closing CTA. An outline variant exists in `ShopLink` but is not currently mounted in the six sections. Preserve its actual implementation rather than inventing additional variants.

Hover and keyboard focus roll each character through a clipped duplicate; delays cascade in (15ms) increments, with a (.35s) transform transition. The arrow shifts (2px, -2px) on hover and the full action scales to (.98) when active. Links retain their accessible full-text label while visual duplicate lettering is hidden from assistive technology. Footer links use the same lettering pattern plus a hover underline.

The existing functional header now has one continuous frosted surface across all storefront routes. The inner brand, navigation and actions have transparent backgrounds rather than separate white islands. Routing, account/cart labels and counts remain live. Desktop product menus open on pointer or focus, close on Escape, and restore trigger focus; mobile uses the existing Radix drawer. No new homepage input primitive was introduced. Header focus uses the existing global cobalt outline (2px) with (3px) offset.

### Cards and collections

Process cards link to existing discovery and product routes. The four orbit tracks rotate over (40s, 30s, 25s, 20s), with the second and fourth reversing direction. The photo scales (1.1) on hover; the small corner arrow is also revealed on keyboard focus.

Collection cards use a six-item grid over a floating shoe image. Their corner arrows appear on hover and focus; hover adds a small upward lift and deeper shadow. Product cards reuse `ProductMedia` and the existing catalogue's names, prices, descriptions and swatches. The product carousel supports direct horizontal scroll and keyboard-focusable arrow controls. `ResizeObserver`, passive scroll handling and an initial animation frame update edge state. Arrow buttons disable at the corresponding boundary using a (2px) tolerance; disabled buttons have opacity (.3) and no hover scale. Scrolling uses the measured card width plus the rail's computed gap, so it follows the responsive layout.

### FAQ

Only one FAQ answer opens at a time. Native buttons expose `aria-expanded` and `aria-controls`; each answer is a labelled region. Opening animates height and opacity over (.35s) with the homepage ease, while the active accent line moves over (.3s). Chevron rotation uses (.35s). The trigger's keyboard outline is inset (-5px) to remain visible inside the clipped rounded card.

### Motion and accessibility

The main ease is `cubic-bezier(.16, 1, .3, 1)`. Shared `Reveal` uses a native `IntersectionObserver` with threshold (.12), disconnecting after its first intersection. It animates opacity and vertical position (28px) over (.85s), with section-specific delays. It immediately exposes content when reduced motion is enabled or observation is unavailable. The native observer is intentional for reliable React StrictMode behavior. Product cards are visible by default. The rail moves horizontally at 22px/s and reverses gently at either end. It pauses on section hover, keyboard focus, explicit pause, hidden document and offscreen rail; touch, wheel and arrow interactions defer movement by 3.5s. Reduced motion disables automatic movement. A pause/resume button accompanies the existing arrows.

The marquee repeats continuously over (25s), pausing on hover. Process photography has scroll-linked vertical movement (-5% to 5%). The decorative collection shoe floats over (18s), and the footer photograph slowly scales and pans over (24s). These are shoe assets already present in the project, not remote or generated replacements.

Reduced-motion preferences stop marquee and orbit CSS animations, remove transitions from letter and selected hover effects, keep rollover duplicates hidden on both hover and keyboard focus, expose reveals immediately, disable the process parallax and ambient Motion loops, make carousel scrolling instant, and set the FAQ answer transition duration to zero. The implementation does not globally disable every remaining hover effect or FAQ accent-line/chevron transition. Preserve the actual scoped behavior and the (2px) focus outline with (5px) offset.

## Do's and Don'ts

### Do:

- **Do** keep Verdant content inside `.soleva-verdant` and apply the shared `.store-glass-header` navbar across every storefront route.
- **Do** preserve the cinematic hero's source, carousel behavior, media, Manrope typography and GSAP motion.
- **Do** keep the chosen Verdant radii, glass surfaces, circular photography, italic statement emphasis and slow motion grammar.
- **Do** use existing local shoe assets, Vietnamese content and actual demonstration catalogue data.
- **Do** retain keyboard labels, visible focus, reduced-motion behavior and mobile layouts.
- **Do** build homepage additions in the existing React and Tailwind stack.

### Don't:

- **Don't** extend homepage content tokens into shopping, checkout, account or admin content; only the shared navbar spans storefront routes.
- **Don't** replace the retained hero or introduce Next.js.
- **Don't** carry Verdant's AI/nature content or fabricated customer proof into SOLEVA.
- **Don't** add a second shared store footer below the homepage's glass footer.
- **Don't** turn decorative horizontal movement into page-level horizontal overflow.
