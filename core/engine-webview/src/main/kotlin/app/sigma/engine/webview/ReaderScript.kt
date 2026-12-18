package app.sigma.engine.webview

/**
 * Reader extraction for the WebView engine.
 *
 * GeckoView has a native extractor, so this script only exists where the
 * platform offers none: pick the largest text container, keep real prose and
 * sub-headings, drop navigation labels, and give up (empty string) rather than
 * present a menu as an article. Result transport is a title line followed by
 * blank-line separated paragraphs.
 */
internal object ReaderScript {

    const val EXTRACT: String = """
        (function () {
          try {
            var candidates = document.querySelectorAll('article, main, [role="main"], section, div');
            var best = document.body, bestLen = 0;
            for (var i = 0; i < candidates.length; i++) {
              var size = (candidates[i].innerText || '').length;
              if (size > bestLen) { bestLen = size; best = candidates[i]; }
            }
            var heading = document.querySelector('h1');
            var title = ((heading && heading.innerText) || document.title || '');
            var parts = [];
            var blocks = best.querySelectorAll('p, h2, h3, li, blockquote');
            for (var j = 0; j < blocks.length; j++) {
              var tag = blocks[j].tagName.toLowerCase();
              var line = (blocks[j].innerText || '').replace(/\s+/g, ' ').trim();
              if (!line) continue;
              if (line.length < 40 && tag !== 'h2' && tag !== 'h3') continue;
              if (parts.length && parts[parts.length - 1] === line) continue;
              parts.push(line);
              if (parts.length >= 300) break;
            }
            if (parts.length < 2) return '';
            var out = title.replace(/\s+/g, ' ').trim() + '\n\n' + parts.join('\n\n');
            return out.length > 60000 ? out.substring(0, 60000) : out;
          } catch (e) {
            return '';
          }
        })();
    """
}
