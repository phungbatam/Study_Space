param(
    [string]$RepoRoot = (Split-Path -Parent $PSScriptRoot),
    [string]$ExpectedVersion = $env:STUDYSPACE_VERSION
)

$ErrorActionPreference = 'Stop'

$effectivePom = Join-Path ([System.IO.Path]::GetTempPath()) ("studyspace-effective-pom-{0}.xml" -f [guid]::NewGuid())
try {
    Push-Location -LiteralPath $RepoRoot
    try {
        & mvn -U help:effective-pom "-Doutput=$effectivePom"
        if ($LASTEXITCODE -ne 0) {
            throw "Effective POM generation failed with exit code $LASTEXITCODE"
        }
    } finally {
        Pop-Location
    }

    if (-not (Test-Path -LiteralPath $effectivePom)) {
        throw "Effective POM was not written: $effectivePom"
    }

    $xml = [xml](Get-Content -LiteralPath $effectivePom -Raw)
    $namespaces = New-Object System.Xml.XmlNamespaceManager($xml.NameTable)
    $namespaces.AddNamespace('m', 'http://maven.apache.org/POM/4.0.0')

    function Get-NodeText($Node, [string]$Name) {
        $child = $Node.SelectSingleNode("m:$Name", $namespaces)
        if ($null -eq $child) {
            return $null
        }
        return $child.InnerText
    }

    $projectVersion = Get-NodeText $xml.DocumentElement 'version'
    if (-not $projectVersion) {
        throw 'Effective POM is missing the project version.'
    }
    if ($ExpectedVersion -and $projectVersion -cne $ExpectedVersion) {
        throw "Effective project version is '$projectVersion', expected '$ExpectedVersion'."
    }

    $pluginNodes = @($xml.SelectNodes('/m:project/m:build/m:plugins/m:plugin', $namespaces))
    function Get-PluginVersion([string]$ArtifactId) {
        foreach ($plugin in $pluginNodes) {
            if ((Get-NodeText $plugin 'artifactId') -eq $ArtifactId) {
                return (Get-NodeText $plugin 'version')
            }
        }
        return $null
    }

    $expectedPlugins = [ordered]@{
        'maven-resources-plugin' = '3.5.0'
        'maven-compiler-plugin' = '3.13.0'
        'maven-surefire-plugin' = '3.2.5'
        'maven-jar-plugin' = '3.4.1'
        'maven-shade-plugin' = '3.5.3'
    }
    foreach ($artifactId in $expectedPlugins.Keys) {
        $actual = Get-PluginVersion $artifactId
        if (-not $actual) {
            throw "Effective POM is missing plugin: $artifactId"
        }
        if ($actual -cne $expectedPlugins[$artifactId]) {
            throw "Unexpected $artifactId version '$actual'; expected '$($expectedPlugins[$artifactId])'."
        }
        Write-Output "$artifactId=$actual"
    }

    $dependencyNodes = @($xml.SelectNodes('/m:project/m:dependencies/m:dependency', $namespaces))
    function Get-DependencyVersion([string]$ArtifactId) {
        foreach ($dependency in $dependencyNodes) {
            if ((Get-NodeText $dependency 'artifactId') -eq $ArtifactId) {
                return (Get-NodeText $dependency 'version')
            }
        }
        return $null
    }

    $expectedDependencies = [ordered]@{
        'flatlaf' = '3.4.1'
        'flatlaf-extras' = '3.4.1'
        'sqlite-jdbc' = '3.45.3.0'
    }
    foreach ($artifactId in $expectedDependencies.Keys) {
        $actual = Get-DependencyVersion $artifactId
        if (-not $actual) {
            throw "Effective POM is missing dependency: $artifactId"
        }
        if ($actual -cne $expectedDependencies[$artifactId]) {
            throw "Unexpected $artifactId version '$actual'; expected '$($expectedDependencies[$artifactId])'."
        }
        Write-Output "$artifactId=$actual"
    }

    Write-Output "project.version=$projectVersion"
    Write-Output 'MAVEN_CONFIGURATION=ok'
} finally {
    Remove-Item -LiteralPath $effectivePom -Force -ErrorAction SilentlyContinue
}
