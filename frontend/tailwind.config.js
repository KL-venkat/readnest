// Purpose: configure Tailwind CSS content scanning.
/** @type {import('tailwindcss').Config} */
export default {
  content: ["./index.html", "./src/**/*.{js,ts,jsx,tsx}"],
  theme: {
    extend: {
      fontFamily: {
        dyslexia: ["Atkinson Hyperlegible", "Comic Sans MS", "sans-serif"],
      },
    },
  },
  plugins: [],
};
