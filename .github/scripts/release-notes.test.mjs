// node --test .github/scripts/*.test.mjs
import assert from 'node:assert/strict';
import { test } from 'node:test';

import { credit, label, loginOfEmail, repoOfUrl } from './release-notes.mjs';

const hash = (n) => String(n).repeat(40).slice(0, 40);
const line = (scope, text, n) => `* ${scope ? `**${scope}:** ` : ''}${text} ([${hash(n).slice(0, 7)}](https://github.com/o/r/commit/${hash(n)}))`;

test('changes without their app get it from the files they changed', () => {
    const apps = { [hash(1)]: ['Instagram'], [hash(2)]: ['YouTube Music', 'Instagram'], [hash(3)]: [] };
    const notes = [
        '### Bug Fixes',
        '',
        line('Instagram - Mascot', 'Already named', 4),
        line(null, 'No scope', 1),
        line('Glass', 'Two apps, listed under each', 2),
        line('Docs', 'No app files, left alone', 3),
        '* A line without a commit link',
    ].join('\n');
    const { notes: labelled, changed } = label(notes, (h) => new Set(apps[h]));
    assert.equal(changed, 2);
    assert.equal(labelled, [
        '### Bug Fixes',
        '',
        line('Instagram - Mascot', 'Already named', 4),
        line('Instagram', 'No scope', 1),
        line('Instagram - Glass', 'Two apps, listed under each', 2),
        line('YouTube Music - Glass', 'Two apps, listed under each', 2),
        line('Docs', 'No app files, left alone', 3),
        '* A line without a commit link',
    ].join('\n'));
});

test('a commit that can\'t be read is left as it is', () => {
    const notes = line('Glass', 'Gone from history', 5);
    const { notes: labelled, changed } = label(notes, () => {
        throw new Error('bad object');
    });
    assert.equal(changed, 0);
    assert.equal(labelled, notes);
});

test('a change someone else wrote names them before the commit link', async () => {
    const authors = { [hash(1)]: 'someone', [hash(2)]: 'owner', [hash(3)]: 'dependabot[bot]', [hash(4)]: null };
    const notes = [
        '### Bug Fixes',
        '',
        line('Instagram', 'By a contributor', 1) + ', closes [#7](https://github.com/o/r/issues/7)',
        line('Instagram', 'By the owner', 2),
        line('Instagram', 'By a bot', 3),
        line('Instagram', 'Nobody known', 4),
        '* A line without a commit link',
    ].join('\n');
    const { notes: credited, credited: n } = await credit(notes, async (h) => authors[h], 'Owner');
    assert.equal(n, 1);
    assert.equal(credited.split('\n')[2],
        `* **Instagram:** By a contributor by [@someone](https://github.com/someone) ([${hash(1).slice(0, 7)}](https://github.com/o/r/commit/${hash(1)})), closes [#7](https://github.com/o/r/issues/7)`);
    assert.deepEqual(credited.split('\n').slice(3), notes.split('\n').slice(3));
});

test('credit leaves a line alone when its author can\'t be found or is already named', async () => {
    const notes = line('Instagram', 'Gone', 5);
    const failed = await credit(notes, async () => {
        throw new Error('offline');
    }, 'owner');
    assert.equal(failed.notes, notes);
    const once = await credit(notes, async () => 'someone', 'owner');
    const twice = await credit(once.notes, async () => 'someone', 'owner');
    assert.equal(twice.credited, 0);
    assert.equal(twice.notes, once.notes);
});

test('logins come from GitHub\'s noreply emails and repos from their URLs', () => {
    assert.equal(loginOfEmail('179530612+DrakeRamorayJr@users.noreply.github.com'), 'DrakeRamorayJr');
    assert.equal(loginOfEmail('someone@users.noreply.github.com'), 'someone');
    assert.equal(loginOfEmail('someone@example.com'), null);
    assert.equal(repoOfUrl('https://github.com/southstar21dev/southstar21-patches.git'), 'southstar21dev/southstar21-patches');
    assert.equal(repoOfUrl('git@github.com:southstar21dev/southstar21-patches.git'), 'southstar21dev/southstar21-patches');
    assert.equal(repoOfUrl('https://example.com/a/b'), null);
});
