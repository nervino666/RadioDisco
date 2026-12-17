param([string]$Md, [string]$Out)
# Converte MANUALE.md in HTML (API Markdown di GitHub) e lo impagina per la finestra dell'app.
$gh = 'C:\Program Files\GitHub CLI\gh.exe'
$text = [IO.File]::ReadAllText($Md, [Text.Encoding]::UTF8)
$tmp = [IO.Path]::GetTempFileName()
[IO.File]::WriteAllText($tmp, (@{ text = $text; mode = 'gfm'; context = 'nervino666/RadioDisco' } | ConvertTo-Json), (New-Object Text.UTF8Encoding $false))
$body = (& $gh api -X POST markdown --input $tmp) -join "`n"
Remove-Item $tmp
# Link dell'indice: do ai titoli lo stesso id che usa GitHub ("1. 📥 Installazione" -> "1--installazione").
$body = [regex]::Replace($body, '<h([1-3]) dir="auto">(.*?)</h\1>', {
    param($m)
    $plain = [regex]::Replace($m.Groups[2].Value, '<[^>]+>', '')
    $slug = ([regex]::Replace($plain.ToLower(), '[^\p{L}\p{Nd}\s-]', '')) -replace ' ', '-'
    '<h' + $m.Groups[1].Value + ' id="' + $slug + '">' + $m.Groups[2].Value + '</h' + $m.Groups[1].Value + '>'
})
# Immagini e link relativi: dal repository pubblico.
$body = $body -replace 'src="screenshots/', 'src="https://raw.githubusercontent.com/nervino666/RadioDisco/main/screenshots/'
$body = $body -replace 'href="LICENSE"', 'href="https://github.com/nervino666/RadioDisco/blob/main/LICENSE"'
# Celle con solo un'icona o un tasto corto (es. "📻", "■", "OK"): strette e senza andare a capo.
# Le altre celle vanno a capo normalmente, così le tabelle restano larghe quanto lo schermo.
$body = [regex]::Replace($body, '<td( align="center")?>([^<\p{L}]{1,6})</td>', '<td class="ic">$2</td>')
# Colonna vuota che separa le due metà delle tabelle (Generi, Regioni): sottilissima.
$body = [regex]::Replace($body, '<td( align="[a-z]+")?>\s*</td>', '<td class="sp"></td>')
$body = [regex]::Replace($body, '<th( align="[a-z]+")?>\s*</th>', '<th class="sp"></th>')
# Icone dei link accanto ai titoli: non servono.
$body = [regex]::Replace($body, '<a [^>]*class="anchor"[^>]*>.*?</a>', '', 'Singleline')
$css = @'
<style>
html,body{margin:0;padding:0;background:#11161c;color:#e6edf3}
body{font-family:sans-serif;font-size:15px;line-height:1.45;padding:10px 14px 24px;overflow-wrap:break-word}
h1{font-size:22px;margin:4px 0 8px}
h2{font-size:18px;color:#ffb36b;margin:22px 0 8px;padding-bottom:4px;border-bottom:1px solid #2d3640}
h3{font-size:16px;margin:16px 0 4px;color:#ffd7a8}
p,li{margin:6px 0}
a{color:#7cc4ff;text-decoration:none}
hr{border:0;border-top:1px solid #2d3640;margin:16px 0}
table{width:100%;border-collapse:collapse;margin:8px 0;table-layout:auto}
th,td{border:1px solid #2d3640;padding:5px 7px;vertical-align:top;word-break:normal;overflow-wrap:break-word}
td.sp,th.sp{width:6px;padding:0;border:0;background:transparent}
th{background:#1b232c;white-space:nowrap;word-break:normal}
tr:nth-child(even) td{background:#161d24}
td.ic{white-space:nowrap;text-align:center;width:1%}
img{max-width:100%;height:auto;border-radius:8px}
code{background:#1b232c;padding:1px 4px;border-radius:4px}
blockquote{margin:8px 0;padding:6px 10px;border-left:3px solid #ffb36b;background:#1b232c}
ul,ol{padding-left:20px}
</style>
'@
$html = "<!DOCTYPE html><html lang=`"it`"><head><meta charset=`"utf-8`"><meta name=`"viewport`" content=`"width=device-width, initial-scale=1`">$css</head><body>$body</body></html>"
[IO.File]::WriteAllText($Out, $html, (New-Object Text.UTF8Encoding $false))
"HTML: " + (Get-Item $Out).Length + " byte"
