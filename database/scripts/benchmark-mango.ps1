$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot '..\..\scripts\Import-BeautyShopEnv.ps1')
Import-BeautyShopEnv

$baseUrl = $env:COUCHDB_URL.TrimEnd('/')
$couchUri = [Uri]$baseUrl
if ($couchUri.DnsSafeHost -notin @('localhost', '127.0.0.1', '::1')) {
    throw 'Benchmark script only runs against a local CouchDB instance. Use a disposable local/staging dataset.'
}
$database = if ($env:COUCHDB_DATABASE) { $env:COUCHDB_DATABASE } else { 'beauty_shop' }
$credential = [Convert]::ToBase64String(
    [Text.Encoding]::UTF8.GetBytes("$($env:COUCHDB_USERNAME):$($env:COUCHDB_PASSWORD)")
)
$headers = @{ Authorization = "Basic $credential" }
$dbUrl = "$baseUrl/$database"
$selector = @{ type = 'product' }
$query = @{ selector = $selector; limit = 500 }
$json = $query | ConvertTo-Json -Depth 10 -Compress

function Get-MangoProductCount {
    $count = 0
    $bookmark = $null

    while ($true) {
        $pageQuery = @{ selector = $selector; limit = 500 }
        if ($bookmark) { $pageQuery.bookmark = $bookmark }
        $pageJson = $pageQuery | ConvertTo-Json -Depth 10 -Compress
        $page = Invoke-RestMethod -Uri "$dbUrl/_find" -Headers $headers `
            -Method Post -ContentType 'application/json' -Body $pageJson
        $pageCount = @($page.docs).Count
        $count += $pageCount

        if ($pageCount -lt 500) { return $count }
        if ([string]::IsNullOrWhiteSpace($page.bookmark) -or $page.bookmark -eq $bookmark) {
            throw 'Mango pagination did not return a progressing bookmark.'
        }
        $bookmark = $page.bookmark
    }
}

$explain = Invoke-RestMethod -Uri "$dbUrl/_explain" -Headers $headers `
    -Method Post -ContentType 'application/json' -Body $json

# Warm both paths once so the report is less affected by first-request setup.
$null = Invoke-RestMethod -Uri "$dbUrl/_all_docs?include_docs=true" -Headers $headers
$null = Get-MangoProductCount

$legacyTimes = @()
$mangoTimes = @()
$legacyCount = 0
$mangoCount = 0
for ($run = 0; $run -lt 5; $run++) {
    $legacyTime = Measure-Command {
        $response = Invoke-RestMethod -Uri "$dbUrl/_all_docs?include_docs=true" -Headers $headers
        $legacyCount = @($response.rows | Where-Object {
            $_.doc.type -eq 'product'
        }).Count
    }
    $legacyTimes += $legacyTime.TotalMilliseconds

    $mangoTime = Measure-Command {
        $mangoCount = Get-MangoProductCount
    }
    $mangoTimes += $mangoTime.TotalMilliseconds
}

$legacyMedian = ($legacyTimes | Sort-Object)[2]
$mangoMedian = ($mangoTimes | Sort-Object)[2]
if ($legacyCount -ne $mangoCount) {
    throw "Result mismatch: _all_docs=$legacyCount, Mango=$mangoCount"
}

[PSCustomObject]@{
    Database = $database
    Selector = ($selector | ConvertTo-Json -Compress)
    MangoIndex = $explain.index
    ResultCount = $mangoCount
    Runs = 5
    AllDocsMedianMs = [Math]::Round($legacyMedian, 2)
    MangoMedianMs = [Math]::Round($mangoMedian, 2)
} | Format-List
