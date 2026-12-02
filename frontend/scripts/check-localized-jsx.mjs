import { readdirSync, readFileSync } from "node:fs";
import { join, relative } from "node:path";
import { fileURLToPath } from "node:url";
import ts from "typescript";

const sourceRoot = fileURLToPath(new URL("../src/", import.meta.url));
const userFacingAttributes = new Set(["alt", "aria-label", "aria-description", "aria-valuetext", "label", "placeholder", "title"]);
const issues = [];

function collectTsxFiles(directory) {
  return readdirSync(directory, { withFileTypes: true }).flatMap((entry) => {
    const path = join(directory, entry.name);
    if (entry.isDirectory()) return collectTsxFiles(path);
    return entry.isFile() && /\.(tsx|jsx)$/u.test(entry.name) ? [path] : [];
  });
}

for (const path of collectTsxFiles(sourceRoot)) {
  const source = ts.createSourceFile(path, readFileSync(path, "utf8"), ts.ScriptTarget.Latest, true, ts.ScriptKind.TSX);
  const report = (node) => {
    const { line } = source.getLineAndCharacterOfPosition(node.getStart(source));
    issues.push(`${relative(sourceRoot, path)}:${line + 1}: move this visible string to a translation resource`);
  };

  function inspect(node) {
    if (ts.isJsxText(node) && node.getText(source).trim()) report(node);
    if (
      ts.isJsxExpression(node)
      && node.expression
      && (ts.isStringLiteral(node.expression) || ts.isNoSubstitutionTemplateLiteral(node.expression))
    ) report(node);
    if (ts.isJsxAttribute(node) && node.initializer && userFacingAttributes.has(node.name.getText(source))) {
      if (ts.isStringLiteral(node.initializer)) report(node);
    }
    ts.forEachChild(node, inspect);
  }

  inspect(source);
}

if (issues.length) {
  console.error(issues.join("\n"));
  process.exitCode = 1;
} else {
  console.log("Localized JSX check passed.");
}
