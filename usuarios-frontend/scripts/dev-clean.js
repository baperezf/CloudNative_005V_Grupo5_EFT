import { readdir, readFile, unlink } from 'node:fs/promises';
import { execFile, spawn } from 'node:child_process';
import { dirname, resolve } from 'node:path';
import { promisify } from 'node:util';
import { fileURLToPath } from 'node:url';

const projectRoot = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const lockDirectory = resolve(projectRoot, 'node_modules', '.vite', 'lock');
const execFileAsync = promisify(execFile);

async function isProcessAlive(pid) {
    if (process.platform === 'win32') {
        const { stdout } = await execFileAsync('powershell.exe', [
            '-NoLogo',
            '-NoProfile',
            '-NonInteractive',
            '-Command',
            `(Get-Process -Id ${pid} -ErrorAction SilentlyContinue) -ne $null`,
        ]);
        return stdout.trim().toLowerCase() === 'true';
    }

    try {
        process.kill(pid, 0);
        return true;
    } catch (error) {
        return error.code !== 'ESRCH';
    }
}

async function removeOrphanedCommandLocks() {
    let files;
    try {
        files = await readdir(lockDirectory);
    } catch (error) {
        if (error.code === 'ENOENT') {
            return;
        }
        throw error;
    }

    for (const file of files) {
        if (!file.endsWith('.json')) {
            continue;
        }

        const lockPath = resolve(lockDirectory, file);
        let record;
        try {
            record = JSON.parse(await readFile(lockPath, 'utf8'));
        } catch (error) {
            if (error.code === 'ENOENT' || error instanceof SyntaxError) {
                continue;
            }
            throw error;
        }

        if (record === null || typeof record !== 'object') {
            continue;
        }

        const sameProject = typeof record.root === 'string'
            && resolve(record.root).toLowerCase() === projectRoot.toLowerCase();
        if (record.command !== 'dev' || record.mode !== 'development' || !sameProject) {
            continue;
        }

        if (!Number.isInteger(record.pid) || record.pid <= 0 || await isProcessAlive(record.pid)) {
            continue;
        }

        try {
            await unlink(lockPath);
            console.log(`Removed orphaned Vite lock for PID ${record.pid}.`);
        } catch (error) {
            if (error.code !== 'ENOENT') {
                throw error;
            }
        }
    }
}

await removeOrphanedCommandLocks();

const viteCli = resolve(projectRoot, 'node_modules', 'vite', 'bin', 'vite.js');
const vite = spawn(process.execPath, [viteCli, ...process.argv.slice(2)], {
    cwd: projectRoot,
    stdio: 'inherit',
});

vite.on('error', (error) => {
    console.error('Unable to start Vite:', error);
    process.exitCode = 1;
});

vite.on('exit', (code) => {
    process.exitCode = code ?? 1;
});
