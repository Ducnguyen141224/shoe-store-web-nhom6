# SOLEVA

<!-- impeccable:product-schema 1 -->

## Platform

web

## Product Purpose

Vietnamese shoe storefront. Visitors discover shoes by category, gender and collection, select size/color, add products to the cart and complete the existing checkout flow.

## Stack

Existing React, Vite, TypeScript, React Router, Tailwind CSS v4, Motion, GSAP and Lucide React. The user explicitly requires React and Tailwind CSS and excludes Next.js.

## Brand Commitments

SOLEVA; Vietnamese interface. Keep the existing animated home hero (`CinematicIntro`, `useHeroCarousel`, `heroSlides`) and its media. The user selected Verdant as the visual and motion reference for all remaining homepage sections; replace its content and images with Soleva content and shoe imagery. The user subsequently requested one continuous frosted floating rounded navbar across all storefront routes; retain SOLEVA identity and the existing route/menu/cart functionality.

## Evidence on Hand

`src/data/products.ts` contains the existing demonstration catalogue, prices and descriptions. Product/category/hero images are in `public/images/`. Header, cart, filters and checkout routes already work. No product REST API is implemented in the related backend. Existing reviews are demonstration copy, not verified customer evidence.

## Capabilities and Constraints

Verdant content changes remain limited to the homepage, including its corrected bounded product carousel and inset glass footer. The shared storefront navbar is explicitly authorized across all shop routes, including products, cart, checkout and account. Preserve their page content, existing cart behavior and the independent admin interface. Reuse existing assets, product data and components. Preserve the user's unrelated working changes. Do not invent shipping terms, testimonials or product performance metrics.
