// Dumps the tree-sitter-c-sharp tree of each file read from stdin, in the shape of GumTree's tree-sitter conversion:
// every node, named or anonymous, with its type and UTF-16 offsets, and the source text as label of the leaves.
// Output: for each file "FILE <path>" then "<depth> <type> <start> <end> [label]" lines, labels with \n \r \t \\ escaped.
// This is the format of CSharpTreeGenerator.dump, which CSharpTreeSitterComparison compares with.
// Build against tree-sitter-c-sharp v0.24.0 (src/parser.c, src/scanner.c) and the tree-sitter v0.25.10 runtime (lib/src/lib.c), e.g.
//   cc -O2 -I tree-sitter/lib/include -I tree-sitter/lib/src csharp-dump.c tree-sitter/lib/src/lib.c tree-sitter-c-sharp/src/parser.c tree-sitter-c-sharp/src/scanner.c -o csharp-dump
// Run: find tmp/csharp-corpus -name '*.cs' | sort | ./csharp-dump tree-sitter.txt
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <tree_sitter/api.h>
const TSLanguage *tree_sitter_c_sharp(void);
static uint32_t *u16; static const char *src;
static void esc(FILE *o, const char *s, uint32_t n) {
  for (uint32_t i = 0; i < n; i++) { char c = s[i];
    if (c == '\n') fputs("\\n", o); else if (c == '\r') fputs("\\r", o); else if (c == '\t') fputs("\\t", o); else if (c == '\\') fputs("\\\\", o); else fputc(c, o); }
}
static void walk(FILE *o, TSNode n, int d) {
  uint32_t s = ts_node_start_byte(n), e = ts_node_end_byte(n), c = ts_node_child_count(n);
  fprintf(o, "%d %s%s %u %u", d, ts_node_is_missing(n) ? "MISSING:" : "", ts_node_type(n), u16[s], u16[e]);
  if (c == 0) { fputc(' ', o); esc(o, src + s, e - s); }
  fputc('\n', o);
  for (uint32_t i = 0; i < c; i++) walk(o, ts_node_child(n, i), d + 1);
}
int main(int argc, char **argv) {
  TSParser *parser = ts_parser_new(); ts_parser_set_language(parser, tree_sitter_c_sharp());
  FILE *o = fopen(argv[1], "w"); char line[4096];
  while (fgets(line, sizeof line, stdin)) {
    line[strcspn(line, "\n")] = 0;
    FILE *f = fopen(line, "rb"); if (!f) continue; fseek(f, 0, SEEK_END); long sz = ftell(f); rewind(f);
    char *buf = malloc(sz + 1); fread(buf, 1, sz, f); buf[sz] = 0; fclose(f); src = buf;
    u16 = malloc((sz + 1) * sizeof(uint32_t)); uint32_t k = 0;
    for (long i = 0; i <= sz; ) { unsigned char ch = (unsigned char)buf[i]; int len = ch < 0x80 ? 1 : ch < 0xE0 ? 2 : ch < 0xF0 ? 3 : 4;
      if (i == sz) { u16[i] = k; break; }
      for (int j = 0; j < len && i + j <= sz; j++) u16[i + j] = k; k += (len == 4 ? 2 : 1); i += len; }
    TSTree *t = ts_parser_parse_string(parser, NULL, buf, sz);
    fprintf(o, "FILE %s\n", line); walk(o, ts_tree_root_node(t), 0);
    ts_tree_delete(t); free(buf); free(u16);
  }
  fclose(o); return 0;
}
