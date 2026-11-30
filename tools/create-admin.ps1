$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
if ((Get-Content -LiteralPath (Join-Path $projectRoot '.gitignore')) -notcontains '/log/') {
    throw '请先在 .gitignore 中忽略 /log/。'
}
$applicationJar = Join-Path $projectRoot 'scnu-campus-wall-app/target/scnu-campus-wall-app.jar'
if (-not (Test-Path -LiteralPath $applicationJar)) { throw '请先在项目根目录执行 mvn verify。' }
$libraryRoot = Join-Path $projectRoot 'log/admin-init-lib'
New-Item -ItemType Directory -Force -Path $libraryRoot | Out-Null
Add-Type -AssemblyName System.IO.Compression.FileSystem
$archive = [System.IO.Compression.ZipFile]::OpenRead($applicationJar)
$classpathEntries = [System.Collections.Generic.List[string]]::new()
try {
    foreach ($entry in $archive.Entries) {
        if ($entry.FullName.StartsWith('BOOT-INF/lib/') -and $entry.Name.EndsWith('.jar')) {
            $destination = Join-Path $libraryRoot ([System.IO.Path]::GetFileName($entry.Name))
            [System.IO.Compression.ZipFileExtensions]::ExtractToFile($entry, $destination, $true)
            $classpathEntries.Add($destination)
        }
    }
} finally { $archive.Dispose() }
& java -cp ($classpathEntries -join [System.IO.Path]::PathSeparator) (Join-Path $PSScriptRoot 'CreateAdmin.java') (Join-Path $PSScriptRoot 'admin-account-init.xml')
if ($LASTEXITCODE -ne 0) { throw '管理员初始化未成功。' }
