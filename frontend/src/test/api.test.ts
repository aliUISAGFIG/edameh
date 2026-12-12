import { describe, it, expect } from 'vitest';
import { api } from '@/api/endpoints';
import { apiBase } from '@/app/config/env';
import { db } from '@/mocks/data';

describe('Vertragsregeln der Mock API', () => {

  it('verbirgt eigene, geschlossene und gelöschte Anzeigen öffentlich', async () => {
    db.sessionId = 1;

    const list = await api.anzeigen('size=50');

    expect(
        list.content.every(
            (a) => ![1, 5, 9, 99].includes(a.id),
        ),
    ).toBe(true);

    expect(
        (await api.meine('')).content.map((a) => a.id),
    ).toContain(9);

    await expect(
        api.anzeige(99),
    ).rejects.toMatchObject({
      status: 404,
    });
  });
  it('lädt zuerst die neuesten Nachrichten und sortiert sie chronologisch', async () => {
    db.sessionId = 1;

    const conversation = db.conversations[0]!;
    const vorlage = conversation.nachrichten[0]!;

    conversation.nachrichten = Array.from(
        { length: 55 },
        (_, i) => ({
          ...vorlage,
          id: i + 1,
          inhalt: `Nachricht ${i + 1}`,
          gesendetAm: new Date(
              Date.UTC(2026, 0, 1, 12, i),
          ).toISOString(),
        }),
    );

    const ersteSeite = await api.messages(1, 0);

    expect(ersteSeite.content).toHaveLength(50);
    expect(ersteSeite.totalElements).toBe(55);
    expect(ersteSeite.totalPages).toBe(2);

    expect(ersteSeite.content[0]?.id).toBe(6);
    expect(ersteSeite.content.at(-1)?.id).toBe(55);

    const zweiteSeite = await api.messages(1, 1);

    expect(
        zweiteSeite.content.map((m) => m.id),
    ).toEqual([1, 2, 3, 4, 5]);
  });
  it.each(['oeffentlich', 'meine'])(
      'lehnt zu große Anzeigen-Offsets ab: %s',
      async (liste) => {
        db.sessionId = 1;

        const query = 'page=2147483647&size=50';

        const anfrage =
            liste === 'meine'
                ? api.meine(query)
                : api.anzeigen(query);

        await expect(anfrage).rejects.toMatchObject({
          status: 400,
          details: {
            code: 'VALIDATION_ERROR',
            fieldErrors: {
              page: 'Die Seitennummer ist zu groß.',
            },
          },
        });
      },
  );

  it('erlaubt geschlossene Details nur Beteiligten und verweigert immer neue Starts', async () => {
    db.sessionId = 3;

    expect(
        (await api.anzeige(9)).id,
    ).toBe(9);

    await expect(
        api.startConversation(9, 'Hallo!'),
    ).rejects.toMatchObject({
      status: 409,
    });

    await expect(
        api.startConversation(99, 'Hallo!'),
    ).rejects.toMatchObject({
      status: 409,
    });

    db.sessionId = 4;

    await expect(
        api.anzeige(9),
    ).rejects.toMatchObject({
      status: 403,
    });

    await expect(
        api.messages(1, 0),
    ).rejects.toMatchObject({
      status: 403,
    });
  });

  it('verweigert eigene Anfragen und verwendet bestehende aktive Unterhaltungen wieder', async () => {
    db.sessionId = 1;

    await expect(
        api.startConversation(1, 'Hallo!'),
    ).rejects.toMatchObject({
      status: 409,
    });

    db.sessionId = 2;

    const one = await api.startConversation(
        1,
        'Hallo!',
    );

    const two = await api.startConversation(
        1,
        'Hallo!',
    );

    expect(one).toEqual(two);
    expect(one.neuErstellt).toBe(false);

    expect(db.conversations).toHaveLength(3);
  });


  it.each([
    '',
    '   ',
    'a'.repeat(2001),
  ])('weist ungültige erste Nachrichten ab', async (inhalt) => {
    db.sessionId = 1;

    await expect(
        api.startConversation(4, inhalt),
    ).rejects.toMatchObject({
      status: 400,
    });

    expect(db.conversations).toHaveLength(3);
  });

  // Prüft den Start, die Wiederverwendung und beide Postfächer.
  it('erstellt eine Unterhaltung gemeinsam mit der ersten Nachricht', async () => {
    db.sessionId = 1;

    const first = await api.startConversation(
        4,
        '  Hallo, ich möchte mithelfen.  ',
    );

    expect(first.neuErstellt).toBe(true);
    expect(first.anzeigeId).toBe(4);

    expect(db.conversations).toHaveLength(4);

    const c = db.conversations.find(
        (c) => c.id === first.id,
    );

    expect(c?.nachrichten).toHaveLength(1);

    expect(c?.nachrichten[0]).toMatchObject({
      inhalt: 'Hallo, ich möchte mithelfen.',
      absender: { id: 1 },
      gelesen: false,
    });


    const second = await api.startConversation(
        4,
        'Andere Nachricht',
    );

    expect(second).toEqual({
      id: first.id,
      anzeigeId: 4,
      neuErstellt: false,
    });

    expect(db.conversations).toHaveLength(4);
    expect(c?.nachrichten).toHaveLength(1);

    expect(c?.nachrichten[0]?.inhalt).toBe(
        'Hallo, ich möchte mithelfen.',
    );

    const eigenesPostfach = await api.conversations();

    expect(
        eigenesPostfach.find(
            (c) => c.id === first.id,
        ),
    ).toMatchObject({
      anderePerson: {
        id: 4,
      },
      letzteNachricht: {
        inhalt: 'Hallo, ich möchte mithelfen.',
      },
      ungeleseneNachrichten: 0,
    });


    db.sessionId = 4;

    const anderesPostfach = await api.conversations();

    expect(
        anderesPostfach.find(
            (c) => c.id === first.id,
        ),
    ).toMatchObject({
      anderePerson: {
        id: 1,
      },
      letzteNachricht: {
        inhalt: 'Hallo, ich möchte mithelfen.',
      },
      ungeleseneNachrichten: 1,
    });
  });


  it('sortiert Unterhaltungen absteigend nach letzter Nachricht und ID', async () => {
    db.sessionId = 1;

    db.conversations[1]!
        .nachrichten.at(-1)!
        .gesendetAm = '2026-09-29T10:00:00';

    db.conversations[2]!
        .nachrichten.at(-1)!
        .gesendetAm = '2026-09-29T10:00:00';

    const result = await api.conversations();

    expect(
        result.map((c) => c.id),
    ).toEqual([3, 2, 1]);
  });

  it('schützt Änderungen mit CSRF und gibt öffentliche Profile ohne E-Mail aus', async () => {
    db.sessionId = 1;

    const denied = await fetch(
        `${apiBase}/api/anzeigen/1`,
        {
          method: 'DELETE',
        },
    );

    expect(denied.status).toBe(403);

    expect(
        await api.publicProfile(1),
    ).not.toHaveProperty('eMail');
  });

  it('hält Anzeigename, Session und Profil nach Bearbeitung konsistent', async () => {
    db.sessionId = 1;

    await api.updateProfile({
      anzeigename: 'Lena Beispiel',
      ueberMich: null,
      standort: null,
      arbeitsweise: null,
      githubLink: null,
      linkedinLink: null,
      technologieIds: [],
    });

    expect(
        (await api.me())?.anzeigename,
    ).toBe('Lena Beispiel');

    expect(
        (await api.anzeige(1)).eigentuemer.anzeigename,
    ).toBe('Lena Beispiel');
  });
});