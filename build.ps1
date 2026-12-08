param(
    [string]$ServerRoot,
    [string]$JavaHome = $env:JAVA_HOME
)
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot
if ($JavaHome) { $env:JAVA_HOME = $JavaHome }
if ($ServerRoot) {
    $coreJar = Join-Path $ServerRoot 'versions\26.3\shiroha-26.3.jar'
    $bootstrapJar = Join-Path $ServerRoot 'server.jar'
    if (!(Test-Path -LiteralPath $coreJar) -or !(Test-Path -LiteralPath $bootstrapJar)) {
        throw '需要已经启动过的 Shiroha 26.3 目录，包含 server.jar 与 versions\26.3\shiroha-26.3.jar'
    }
    New-Item -ItemType Directory -Force -Path 'lib\runtime' | Out-Null
    Copy-Item -LiteralPath $coreJar -Destination 'lib\shiroha-26.3.jar'
    Copy-Item -LiteralPath $bootstrapJar -Destination 'lib\leavesclip.jar'
    $runtimeRoot = Join-Path $ServerRoot 'libraries'
    Get-ChildItem -LiteralPath $runtimeRoot -Recurse -Filter '*.jar' -File | ForEach-Object {
        $relative = $_.FullName.Substring($runtimeRoot.Length + 1)
        $destination = Join-Path 'lib\runtime' $relative
        New-Item -ItemType Directory -Force -Path (Split-Path -Parent $destination) | Out-Null
        Copy-Item -LiteralPath $_.FullName -Destination $destination
    }
}
if (!(Test-Path -LiteralPath 'lib\shiroha-26.3.jar')) { throw '首次构建请传入 -ServerRoot 指向匹配的服务端目录' }
# 每次迭代构建自动增加补丁版本；资源与 Jar 名称共用相同版本。
$propertiesFile = Join-Path $PSScriptRoot 'gradle.properties'
$propertiesText = [IO.File]::ReadAllText($propertiesFile)
$versionMatch = [regex]::Match($propertiesText, '(?m)^pluginVersion=(\d+)\.(\d+)\.(\d+)')
if (!$versionMatch.Success) { throw 'gradle.properties 缺少有效 pluginVersion' }
$newVersion = '{0}.{1}.{2}' -f $versionMatch.Groups[1].Value, $versionMatch.Groups[2].Value, ([int]$versionMatch.Groups[3].Value + 1)
$propertiesText = [regex]::Replace($propertiesText, '(?m)^pluginVersion=.*$', "pluginVersion=$newVersion")
[IO.File]::WriteAllText($propertiesFile, $propertiesText, [Text.UTF8Encoding]::new($false))
& .\gradlew.bat check jar --console=plain
if ($LASTEXITCODE -ne 0) { throw '构建失败，请查看上方输出' }
Get-Item -LiteralPath "build\libs\CloudSpawnControl-$newVersion.jar"

