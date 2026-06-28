# Design System: CognitiveBot Chatbot Interface
**Project ID:** projects/cognitivebot-react-gui

## 1. Visual Theme & Atmosphere
CognitiveBot uses a **futuristic, glassmorphic dark-mode** design language. The atmosphere is **immersive, premium, and clean**, utilizing deep neon accents and soft backdrop blurs to establish visual depth. Deep space-inspired background layers with floating gradient spheres create a sense of life, while clean typography keeps the interface functional and readable.

## 2. Color Palette & Roles
We use HSL-harmonized shades and vibrant neon gradients to convey intelligence and modern capability:

* **Midnight Void (#0a0813):** Deep primary backdrop color. Prevents eye strain and serves as the dark canvas.
* **Ethereal Glass (#ffffff08):** High-transparency white. Used for backgrounds of cards and containers to create the glassmorphism sheet effect.
* **Hyper-Purple (#7928ca) to Neon-Pink (#ff0080) Gradient:** The primary accent gradient. Used for branding elements, primary action buttons, user chat bubbles, and brand logos.
* **Cyber-Cyan (#00f2fe) to Electric-Blue (#4facfe) Gradient:** The secondary accent gradient. Used for system status pills, sub-headers, and assistant source tags.
* **Emerald Glow (#10b981):** A rich, neon green. Represents active statuses and successful operations.
* **Crimson Glow (#f43f5e):** A bright red. Used for destructive actions (e.g. deleting sessions/FAQs) and system error states.

## 3. Typography Rules
* **Font Family:** `Outfit` (sans-serif) for primary UI text, headers, and dashboard details. High geometric circularity provides a modern, sleek tech aesthetic.
* **Fallback Font:** `Plus Jakarta Sans` for body copy and general layout items requiring high readability.
* **Weights:**
  - `800 / 700` (Bold/Extra Bold) for main titles, logo branding, and header callouts.
  - `500` (Medium) for sidebar session items, action labels, and navigation.
  - `400` (Regular) for assistant responses, message history, and placeholder text.
* **Letter Spacing:** Subtly tracked-in titles (`-0.5px`) for a compact, premium editorial appearance.

## 4. Component Stylings
* **Buttons:**
  - *Primary Actions:* Capsule or rounded-rectangle shape (`rounded-xl` or `border-radius: 12px`), filled with `Hyper-Purple to Neon-Pink` gradient, featuring `0px 4px 15px` shadow. Hovering translates the button upward by `2px` and boosts the shadow glow.
  - *Secondary / Dismiss Actions:* Ghost style with translucent glass backdrop (`rgba(255, 255, 255, 0.03)`), thin border outline, and glowing text on hover.
* **Cards/Containers:**
  - Generously rounded corners (`border-radius: 16px`), filled with `Ethereal Glass` backdrop and a `20px` blur layer. Outlined with a very thin, semi-translucent border (`1px solid rgba(255, 255, 255, 0.08)`) that shines on hover.
* **Inputs/Forms:**
  - Translucent fields (`rgba(255, 255, 255, 0.03)`) with a `10px` border radius. Focus states shift the border outline to a glowing violet glow (`rgba(121, 40, 202, 0.5)`) and add a soft radial drop shadow.

## 5. Layout Principles
* **Structure:** A split-pane dashboard comprising a fixed 320px left-hand sidebar for utility navigation and session histories, and a flexible right-hand panel for sandboxed interfaces.
* **Gaps & Margins:**
  - Content containers use generous `24px` to `32px` padding to give text breathability.
  - Cards and lists use a tight `6px` to `12px` margin spacing for cohesive grouping.
* **Grid Alignments:** Responsive card grid using CSS grid layout with auto-fitting configurations (`repeat(auto-fill, minmax(340px, 1fr))`) to support all screen widths dynamically.
