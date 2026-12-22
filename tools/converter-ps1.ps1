# Prepara um jogo de PlayStation guardado em .ccd + .img.ecm para a TV.
# Descompacta o .ecm, confere a soma de verificação e cria o .cue. Não altera os originais.
# Uso: powershell -ExecutionPolicy Bypass -File converter-ps1.ps1 -Nome "Tony Hawk 3"
# A liberação vale só para essa execução; a configuração do Windows não muda.
param(
    [string]$Nome,
    [string]$Arquivo,
    [string]$Destino
)
$ErrorActionPreference = 'Stop'

# Só C# 5: é o que o PowerShell do Windows compila.
Add-Type -TypeDefinition @'
using System;
using System.IO;

public static class EcmDecoder
{
    static readonly byte[] EccForward = new byte[256];
    static readonly byte[] EccBackward = new byte[256];
    static readonly uint[] EdcTable = new uint[256];

    static EcmDecoder()
    {
        for (int i = 0; i < 256; i++)
        {
            int j = ((i << 1) ^ ((i & 0x80) != 0 ? 0x11D : 0)) & 0xFF;
            EccForward[i] = (byte)j;
            EccBackward[i ^ j] = (byte)i;
            uint edc = (uint)i;
            for (int k = 0; k < 8; k++) edc = (edc >> 1) ^ ((edc & 1) != 0 ? 0xD8018001u : 0u);
            EdcTable[i] = edc;
        }
    }

    static uint Edc(uint edc, byte[] data, int start, int count)
    {
        for (int i = start; i < start + count; i++) edc = (edc >> 8) ^ EdcTable[(edc ^ data[i]) & 0xFF];
        return edc;
    }

    static void PutEdc(byte[] sector, int start, int count, int target)
    {
        uint edc = Edc(0, sector, start, count);
        for (int i = 0; i < 4; i++) sector[target + i] = (byte)(edc >> (8 * i));
    }

    static void EccBlock(byte[] sector, int majors, int minors, int majorStep, int minorStep, int target)
    {
        int size = majors * minors;
        for (int major = 0; major < majors; major++)
        {
            int index = (major >> 1) * majorStep + (major & 1);
            byte a = 0, b = 0;
            for (int minor = 0; minor < minors; minor++)
            {
                byte value = sector[0x0C + index];
                index += minorStep;
                if (index >= size) index -= size;
                a = EccForward[a ^ value];
                b ^= value;
            }
            a = EccBackward[EccForward[a] ^ b];
            sector[target + major] = a;
            sector[target + major + majors] = (byte)(a ^ b);
        }
    }

    static void PutEcc(byte[] sector)
    {
        EccBlock(sector, 86, 24, 2, 86, 0x81C);
        EccBlock(sector, 52, 43, 86, 88, 0x8C8);
    }

    static void ReadFully(Stream input, byte[] data, int start, int count)
    {
        while (count > 0)
        {
            int read = input.Read(data, start, count);
            if (read <= 0) throw new InvalidDataException("O arquivo .ecm está incompleto.");
            start += read;
            count -= read;
        }
    }

    static int ReadByte(Stream input)
    {
        int value = input.ReadByte();
        if (value < 0) throw new InvalidDataException("O arquivo .ecm está incompleto.");
        return value;
    }

    public static long Decode(string source, string target)
    {
        using (var input = new FileStream(source, FileMode.Open, FileAccess.Read, FileShare.Read, 1 << 20))
        using (var output = new FileStream(target, FileMode.Create, FileAccess.Write, FileShare.None, 1 << 20))
        {
            if (ReadByte(input) != 'E' || ReadByte(input) != 'C' || ReadByte(input) != 'M' || ReadByte(input) != 0)
                throw new InvalidDataException("Este arquivo não está no formato ECM.");
            long length = input.Length;
            byte[] buffer = new byte[65536];
            byte[] sector = new byte[2352];
            uint checksum = 0;
            int shown = -1;
            while (true)
            {
                int value = ReadByte(input);
                int type = value & 3;
                uint count = (uint)(value >> 2) & 0x1F;
                int bits = 5;
                while ((value & 0x80) != 0)
                {
                    value = ReadByte(input);
                    if (bits > 31) throw new InvalidDataException("O arquivo .ecm está corrompido.");
                    count |= (uint)(value & 0x7F) << bits;
                    bits += 7;
                }
                if (count == 0xFFFFFFFF) break;
                count++;
                if (count >= 0x80000000) throw new InvalidDataException("O arquivo .ecm está corrompido.");
                while (count > 0)
                {
                    if (type == 0)
                    {
                        int part = (int)Math.Min(count, (uint)buffer.Length);
                        ReadFully(input, buffer, 0, part);
                        checksum = Edc(checksum, buffer, 0, part);
                        output.Write(buffer, 0, part);
                        count -= (uint)part;
                    }
                    else
                    {
                        Array.Clear(sector, 0, sector.Length);
                        int start = 0x10;
                        if (type == 1)
                        {
                            start = 0;
                            for (int i = 1; i <= 10; i++) sector[i] = 0xFF;
                            sector[0x0F] = 1;
                            ReadFully(input, sector, 0x0C, 3);
                            ReadFully(input, sector, 0x10, 0x800);
                            PutEdc(sector, 0, 0x810, 0x810);
                            PutEcc(sector);
                        }
                        else
                        {
                            // O endereço do setor fica zerado de propósito: o ECC do modo 2 não o inclui.
                            ReadFully(input, sector, 0x14, type == 2 ? 0x804 : 0x918);
                            Array.Copy(sector, 0x14, sector, 0x10, 4);
                            if (type == 2)
                            {
                                PutEdc(sector, 0x10, 0x808, 0x818);
                                PutEcc(sector);
                            }
                            else PutEdc(sector, 0x10, 0x91C, 0x92C);
                        }
                        checksum = Edc(checksum, sector, start, 2352 - start);
                        output.Write(sector, start, 2352 - start);
                        count--;
                    }
                    int percent = (int)(input.Position * 100 / length);
                    if (percent != shown)
                    {
                        shown = percent;
                        Console.Write("\rDescompactando: " + percent + "%");
                    }
                }
            }
            Console.WriteLine();
            uint expected = 0;
            for (int i = 0; i < 4; i++) expected |= (uint)ReadByte(input) << (8 * i);
            if (expected != checksum) throw new InvalidDataException("A soma de verificação não confere. O arquivo .ecm está corrompido.");
            return output.Length;
        }
    }
}
'@

function Format-Time([int]$frames) {
    '{0:00}:{1:00}:{2:00}' -f [int][math]::Floor($frames / 4500), [int][math]::Floor(($frames % 4500) / 75), ($frames % 75)
}

# Devolve as seções do .ccd, em ordem: nome e valores.
function Read-Ccd([string]$path) {
    $sections = @()
    foreach ($line in [IO.File]::ReadAllLines($path)) {
        if ($line -match '^\s*\[(.+?)\]\s*$') {
            $sections += @{ Name = $Matches[1]; Values = @{} }
        } elseif ($line -match '^\s*([^=]+?)\s*=\s*(.*?)\s*$' -and $sections.Count) {
            $sections[-1].Values[$Matches[1].ToUpperInvariant()] = $Matches[2]
        }
    }
    , $sections
}

function New-Cue($sections, [string]$binName) {
    $modes = @{ '0' = 'AUDIO'; '1' = 'MODE1/2352'; '2' = 'MODE2/2352' }
    $cue = @("FILE `"$binName`" BINARY")
    foreach ($section in $sections) {
        if ($section.Name -notmatch '^TRACK\s+(\d+)$') { continue }
        $number = [int]$Matches[1]
        $values = $section.Values
        $mode = $modes[[string]$values['MODE']]
        if (-not $mode -or $null -eq $values['INDEX 1']) {
            throw "O .ccd descreve a faixa $number de um jeito que este script não conhece."
        }
        $cue += '  TRACK {0:00} {1}' -f $number, $mode
        foreach ($index in 0, 1) {
            $start = $values["INDEX $index"]
            if ($null -ne $start) { $cue += '    INDEX {0:00} {1}' -f $index, (Format-Time ([int]$start)) }
        }
    }
    if ($cue.Count -eq 1) { throw 'O .ccd não descreve nenhuma faixa.' }
    $cue
}

function Select-Game {
    Add-Type -AssemblyName System.Windows.Forms
    $dialog = New-Object System.Windows.Forms.OpenFileDialog
    $dialog.Title = 'Escolha o arquivo .img.ecm do jogo'
    $dialog.Filter = 'Jogo compactado (*.ecm)|*.ecm'
    if ($dialog.ShowDialog() -ne [System.Windows.Forms.DialogResult]::OK) { throw 'Nenhum arquivo escolhido.' }
    $dialog.FileName
}

$partial = $null
try {
    if (-not $Arquivo) { $Arquivo = Select-Game }
    $ecm = Get-Item -LiteralPath $Arquivo
    $base = $ecm.Name -replace '(\.(img|bin))?\.ecm$', ''
    $ccd = [IO.Path]::Combine($ecm.DirectoryName, "$base.ccd")
    if (-not [IO.File]::Exists($ccd)) { throw "Falta o arquivo $base.ccd na mesma pasta." }

    # Nome só com letras sem acento, números, espaço e hífen, para o .cue e o adb.
    if (-not $Nome) { $Nome = $base -replace '\[.*?\]|\(.*?\)', '' }
    $Nome = ($Nome.Normalize('FormD') -replace '[^A-Za-z0-9 \-]', '' -replace '\s+', ' ').Trim()
    if (-not $Nome) { throw 'Informe um nome com -Nome.' }

    if (-not $Destino) { $Destino = [IO.Path]::Combine([Environment]::GetFolderPath('MyDocuments'), 'ROMs', 'PS1') }
    $Destino = [IO.Directory]::CreateDirectory($Destino).FullName
    $bin = [IO.Path]::Combine($Destino, "$Nome.bin")
    $cue = [IO.Path]::Combine($Destino, "$Nome.cue")
    if ([IO.File]::Exists($bin) -or [IO.File]::Exists($cue)) { throw "Já existe `"$Nome`" em $Destino. Use outro -Nome ou apague o antigo." }

    $sections = Read-Ccd $ccd
    $lines = New-Cue $sections "$Nome.bin"

    $partial = "$bin.parte"
    $size = [EcmDecoder]::Decode($ecm.FullName, $partial)
    if ($size % 2352) { throw 'O tamanho final não é o de um CD. O arquivo não serve.' }
    $end = $sections | Where-Object { $_.Name -match '^Entry' -and $_.Values['POINT'] -eq '0xa2' } | Select-Object -Last 1
    if ($end -and $size -ne [long]$end.Values['PLBA'] * 2352) {
        Write-Warning 'O tamanho final é diferente do que o .ccd informa. O jogo pode não abrir.'
    }
    [IO.File]::Move($partial, $bin)
    $partial = $null
    [IO.File]::WriteAllLines($cue, [string[]]$lines, [Text.Encoding]::ASCII)

    Write-Host ''
    Write-Host "Pronto, sem erros. $([math]::Round($size / 1MB)) MB em:" -ForegroundColor Green
    Write-Host "  $bin"
    Write-Host "  $cue"
} catch {
    Write-Host ''
    Write-Host "Não deu certo: $($_.Exception.GetBaseException().Message)" -ForegroundColor Red
    exit 1
} finally {
    if ($partial -and [IO.File]::Exists($partial)) { [IO.File]::Delete($partial) }
}
