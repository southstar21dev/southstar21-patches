// The release notes, as @semantic-release/release-notes-generator writes them, with every change
// labelled with its app: "* **Instagram - Mascot:** ..." for a commit scoped "Mascot", and
// "* **Instagram:** ..." for one with no scope. The app comes from the files the commit changed;
// a change to several apps is listed once under each.
//
// Morphe Manager only marks an app for update when the changelog names it, so this keeps a
// release from going unnoticed even when a commit's scope (checked by app-scope.mjs) slipped
// through, and labels the history from before that check.
//
// A change someone else wrote also gets their GitHub handle, before the commit link so the
// in-app changelog (which drops the link and what follows it) keeps it too:
// "* **Instagram:** Add Edge only by @someone ([abc1234](...))". A plain mention, not a link:
// GitHub links it to the profile all the same, and only plain mentions put the contributors'
// pictures on the release, as its own generated notes do.

import { execFileSync } from 'node:child_process';

import { APPS, appOfScope, appsOfCommit } from './app-scope.mjs';

const BULLET = /^\* (?:\*\*([^*]+?):\*\* )?(.*)$/;
const HASH = /\/commit\/([0-9a-f]{40})\)/;

/** The notes with each change labelled with its app. */
export function label(notes, appsOf = appsOfCommit) {
    let changed = 0;
    const lines = [];
    for (const line of notes.split('\n')) {
        const bullet = BULLET.exec(line);
        const hash = bullet && HASH.exec(line);
        if (!hash || appOfScope(bullet[1])) {
            lines.push(line);
            continue;
        }
        let apps;
        try {
            apps = [...appsOf(hash[1])];
        } catch {
            apps = [];
        }
        if (!apps.length) {
            lines.push(line);
            continue;
        }
        const order = Object.values(APPS);
        apps.sort((a, b) => order.indexOf(a) - order.indexOf(b));
        for (const app of apps) {
            const scope = bullet[1] ? `${app} - ${bullet[1]}` : app;
            lines.push(`* **${scope}:** ${bullet[2]}`);
        }
        changed++;
    }
    return { notes: lines.join('\n'), changed };
}

const NOREPLY = /^(?:\d+\+)?([A-Za-z0-9-]+)@users\.noreply\.github\.com$/i;
const LINK = / \(\[[0-9a-f]{7,}\]\([^)]*\/commit\/[0-9a-f]{40}\)\)/;

/** The GitHub login in a commit email GitHub gave out (id+login@users.noreply.github.com), or null. */
export function loginOfEmail(email) {
    const m = NOREPLY.exec(email || '');
    return m ? m[1] : null;
}

/**
 * The notes with " by @login" on each change whose commit
 * {@code authorOf} (hash to login, or null) says someone other than {@code owner} wrote.
 * Bots are left out.
 */
export async function credit(notes, authorOf, owner) {
    let credited = 0;
    const lines = [];
    for (const line of notes.split('\n')) {
        const bullet = BULLET.exec(line);
        const hash = bullet && HASH.exec(line);
        const link = hash && LINK.exec(line);
        let login = null;
        if (link) {
            try {
                login = await authorOf(hash[1]);
            } catch {
                login = null;
            }
        }
        if (!login || login.toLowerCase() === (owner || '').toLowerCase() || /\[bot\]$|-bot$/i.test(login)
            || mentions(line, login)) {
            lines.push(line);
            continue;
        }
        lines.push(`${line.slice(0, link.index)} by @${login}${line.slice(link.index)}`);
        credited++;
    }
    return { notes: lines.join('\n'), credited };
}

/** Whether {@code line} already names {@code login}, plainly or as a link. */
function mentions(line, login) {
    const escaped = login.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
    return new RegExp(`@${escaped}(?![A-Za-z0-9-])`, 'i').test(line);
}

/**
 * Who wrote a commit: from its email when GitHub made it, else from the GitHub API (the email
 * of an account's own address is only known there). Null when neither says.
 */
export function commitAuthor(repo, token) {
    const cache = new Map();
    return async (hash) => {
        if (cache.has(hash)) return cache.get(hash);
        let login = loginOfEmail(execFileSync('git', ['log', '-1', '--format=%ae', hash], { encoding: 'utf8' }).trim());
        if (!login && repo && token) {
            const response = await fetch(`https://api.github.com/repos/${repo}/commits/${hash}`, {
                headers: { Authorization: `Bearer ${token}`, Accept: 'application/vnd.github+json' },
            });
            if (response.ok) {
                const commit = await response.json();
                login = commit.author && commit.author.type !== 'Bot' ? commit.author.login : null;
            }
        }
        cache.set(hash, login);
        return login;
    };
}

/** "owner/repo" from a GitHub URL (https or ssh), or null. */
export function repoOfUrl(url) {
    const m = /github\.com[/:]([^/]+)\/([^/]+?)(?:\.git)?\/?$/.exec(url || '');
    return m ? `${m[1]}/${m[2]}` : null;
}

export async function generateNotes(pluginConfig, context) {
    // Loaded here rather than at the top, so label() runs (and is tested) without npm ci.
    const generator = await import('@semantic-release/release-notes-generator');
    const notes = await generator.generateNotes(pluginConfig, context);
    const { notes: labelled, changed } = label(notes);
    if (changed) context.logger.log('Labelled %d change(s) in the release notes with their app', changed);
    const repo = repoOfUrl(context.options && context.options.repositoryUrl) || process.env.GITHUB_REPOSITORY;
    const token = (context.env && (context.env.GITHUB_TOKEN || context.env.GH_TOKEN)) || process.env.GITHUB_TOKEN;
    const { notes: out, credited } = await credit(labelled, commitAuthor(repo, token), repo && repo.split('/')[0]);
    if (credited) context.logger.log('Credited %d change(s) in the release notes to their author', credited);
    return out;
}
