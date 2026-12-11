import { describe, it, expect } from 'vitest';
import {
    loginSchema,
    registrationSchema,
} from '@/lib/validation';

describe('Passwortvalidierung', () => {
    const email = 'test@example.com';

    it.each([
        'a'.repeat(72),
        'ä'.repeat(36),
        '😀'.repeat(18),
    ])('akzeptiert Passwörter mit 72 UTF-8-Bytes', (passwort) => {
        expect(
            loginSchema.safeParse({
                eMail: email,
                passwort,
            }).success,
        ).toBe(true);

        expect(
            registrationSchema.safeParse({
                eMail: email,
                anzeigename: 'TestBenutzer',
                passwort,
                passwortBestaetigung: passwort,
            }).success,
        ).toBe(true);
    });

    it.each([
        'a'.repeat(73),
        'ä'.repeat(37),
        '😀'.repeat(19),
        ' '.repeat(8),
    ])('lehnt ungültige Passwörter ab', (passwort) => {
        expect(
            loginSchema.safeParse({
                eMail: email,
                passwort,
            }).success,
        ).toBe(false);

        expect(
            registrationSchema.safeParse({
                eMail: email,
                anzeigename: 'TestBenutzer',
                passwort,
                passwortBestaetigung: passwort,
            }).success,
        ).toBe(false);
    });

    it('verändert eingegebene Passwörter nicht', () => {
        const passwort = '  TestPasswort123  ';

        const result = loginSchema.parse({
            eMail: email,
            passwort,
        });

        expect(result.passwort).toBe(passwort);
    });
});