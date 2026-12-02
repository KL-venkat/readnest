// Purpose: mount the Readnest React application.
import React from "react";
import ReactDOM from "react-dom/client";
import App from "./App";
import "./index.css";

function loadFonts(): void {
  const fontStylesheet = document.createElement("link");
  fontStylesheet.rel = "stylesheet";
  fontStylesheet.href = "https://fonts.googleapis.com/css2?family=Atkinson+Hyperlegible:wght@400;700&family=Noto+Sans:wght@400;500;600;700&family=Noto+Sans+Arabic:wght@400;500;600;700&family=Noto+Sans+Devanagari:wght@400;500;600;700&family=Noto+Sans+Tamil:wght@400;500;600;700&display=optional";
  document.head.append(fontStylesheet);
}

window.addEventListener("load", () => window.setTimeout(loadFonts, 0), { once: true });

ReactDOM.createRoot(document.getElementById("root")!).render(
  <React.StrictMode>
    <App />
  </React.StrictMode>,
);
