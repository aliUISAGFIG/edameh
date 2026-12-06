import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import {
  ArrowLeft,
  ArrowUpRight,
  MessageSquare,
  MapPin,
  Layers3,
} from 'lucide-react';

import { toast } from 'sonner';
import { api } from '@/api/endpoints';
import { useAnzeige, useMe, useConversations } from '@/api/queries';
import { Avatar, ErrorState, Skeleton } from '@/components/shared/common';
import { Button } from '@/components/ui/button';
import { Dialog } from '@/components/ui/dialog';

import {
  anzeigentypen,
  arbeitsweisen,
  datum,
  kategorieName,
  projektstaende,
  safeLink,
} from '@/lib/labels';

import { OwnActions } from './OwnActions';
import { StatusBadge } from './AnzeigeCard';

export function DetailPage() {
  const { id } = useParams();

  const result = useAnzeige(Number(id));
  const me = useMe();
  const conversations = useConversations(!!me.data);

  const navigate = useNavigate();
  const client = useQueryClient();

  const [kontaktOffen, setKontaktOffen] = useState(false);
  const [inhalt, setInhalt] = useState('');

  // Startet eine Unterhaltung erst beim Versand der ersten Nachricht.
  const start = useMutation({
    mutationFn: (text: string) =>
        api.startConversation(Number(id), text),

    onSuccess: async (data) => {
      await Promise.all([
        client.invalidateQueries({
          queryKey: ['unterhaltungen'],
        }),
        client.invalidateQueries({
          queryKey: ['profile'],
        }),
      ]);

      // Bei einer bestehenden Unterhaltung wurde keine Nachricht gesendet.
      if (!data.neuErstellt) {
        return;
      }

      setKontaktOffen(false);
      setInhalt('');

      await navigate(`/nachrichten/${data.id}`);
    },

    onError: (e) => toast.error(e.message),
  });

  if (result.isPending) return <Skeleton />;

  if (result.error)
    return (
        <ErrorState
            error={result.error}
            retry={() => void result.refetch()}
        />
    );

  if (!result.data) return null;

  const a = result.data;
  const own = me.data?.id === a.eigentuemer.id;

  const existing = conversations.data?.find(
      (c) => c.anzeige.id === a.id,
  );

  const bereitsVorhanden = start.data?.neuErstellt === false;

  return (
      <>
        <Link
            to="/anzeigen"
            className="mb-7 inline-flex items-center gap-2 text-sm text-muted-foreground hover:text-primary"
        >
          <ArrowLeft size={16} />
          Zurück zu den Anzeigen
        </Link>

        <div className="grid items-start gap-6 lg:grid-cols-[minmax(0,1fr)_320px]">
          <article className="contents">

            <div className="panel order-0 min-w-0 p-6 md:p-8 lg:col-start-1 lg:row-start-1">
              <div className="mb-5 flex flex-wrap items-center gap-3">
              <span className="badge bg-accent text-primary">
                {anzeigentypen[a.anzeigentyp]}
              </span>

                <StatusBadge status={a.status} />
              </div>

              <h1 className="max-w-3xl text-3xl font-semibold leading-tight md:text-4xl">
                {a.titel}
              </h1>

              <div className="mt-5 flex flex-wrap gap-4 text-sm text-muted-foreground">
              <span className="flex items-center gap-2">
                <Layers3 size={16} />
                {kategorieName(a.kategorie.name)}
              </span>

                {a.arbeitsweisen.map((value) => (
                    <span key={value} className="badge">
                  {arbeitsweisen[value]}
                </span>
                ))}

                {a.standort && (
                    <span className="flex items-center gap-2">
                  <MapPin size={16} />
                      {a.standort}
                </span>
                )}
              </div>

              <div className="mt-6 flex flex-wrap gap-2">
                {a.technologien.map((t) => (
                    <span className="badge" key={t.id}>
                  {t.name}
                </span>
                ))}
              </div>
            </div>

            <aside className="order-1 min-w-0 space-y-5 lg:sticky lg:top-24 lg:col-start-2 lg:row-start-1 lg:row-span-3">
              <div className="panel p-6">
                <p className="eyebrow mb-5">Erstellt von</p>

                <div className="flex items-center gap-3">
                  <Avatar name={a.eigentuemer.anzeigename} />

                  <div>
                    <p className="font-semibold">
                      {a.eigentuemer.anzeigename}
                    </p>

                    <Link
                        className="link text-xs"
                        to={`/profile/${a.eigentuemer.id}`}
                    >
                      Profil ansehen
                    </Link>
                  </div>
                </div>

                <div className="mt-6 border-t pt-6">

                  {own ? (
                      <>
                        <h2 className="mb-3 font-semibold">
                          Deine Anzeige
                        </h2>

                        <OwnActions
                            id={a.id}
                            status={a.status}
                            redirect
                        />
                      </>
                  ) : a.status === 'CLOSED' ? (
                      <>
                        <h2 className="font-semibold">
                          Diese Anzeige ist geschlossen
                        </h2>

                        <p className="mt-2 text-sm text-muted-foreground">
                          Neue Anfragen sind nicht mehr möglich.
                        </p>

                        {existing && (
                            <Button asChild className="mt-4 w-full">
                              <Link to={`/nachrichten/${existing.id}`}>
                                Unterhaltung öffnen
                              </Link>
                            </Button>
                        )}
                      </>
                  ) : (
                      <>
                        <h2 className="font-semibold">
                          Zusammen weiterbauen?
                        </h2>

                        <p className="mt-2 mb-4 text-sm text-muted-foreground">
                          Erzähl kurz, was dich interessiert und wie du
                          mithelfen möchtest.
                        </p>

                        {me.data ? (
                            <>
                              {/* Bestehende Unterhaltungen werden direkt geöffnet. */}
                              {existing ? (
                                  <Button asChild className="w-full">
                                    <Link to={`/nachrichten/${existing.id}`}>
                                      Unterhaltung öffnen
                                    </Link>
                                  </Button>
                              ) : (
                                  <Button
                                      className="w-full"
                                      disabled={
                                          conversations.isPending ||
                                          conversations.isError ||
                                          start.isPending
                                      }
                                      onClick={() => {
                                        start.reset();
                                        setKontaktOffen(true);
                                      }}
                                  >
                                    <MessageSquare />
                                    Nachricht senden
                                  </Button>
                              )}

                              {conversations.isError && (
                                  <Button
                                      variant="outline"
                                      className="mt-2 w-full"
                                      onClick={() => void conversations.refetch()}
                                  >
                                    Erneut versuchen
                                  </Button>
                              )}
                            </>
                        ) : (
                            <>
                              <Button asChild className="w-full">
                                <Link
                                    to={`/anmelden?weiter=${encodeURIComponent(
                                        `/anzeigen/${a.id}`,
                                    )}`}
                                >
                                  Jetzt anmelden
                                  <ArrowUpRight />
                                </Link>
                              </Button>

                              <Link
                                  className="link mt-3 block text-center text-sm"
                                  to={`/registrieren?weiter=${encodeURIComponent(
                                      `/anzeigen/${a.id}`,
                                  )}`}
                              >
                                Registrieren
                              </Link>
                            </>
                        )}
                      </>
                  )}
                </div>
              </div>

              <div className="border-l-2 border-primary/30 px-5 py-2">
                <h3 className="font-semibold text-primary">
                  Ein gutes Gespräch ist ein Anfang.
                </h3>

                <p className="mt-3 text-sm text-muted-foreground">
                  Bleib konkret und offen. Gemeinsam entscheidet ihr,
                  wie eure Zusammenarbeit aussehen soll.
                </p>
              </div>
            </aside>

            <section className="order-2 min-w-0 px-1 py-2 lg:col-start-1 lg:row-start-2">
              <h2 className="mb-5 text-xl font-semibold">
                Über das Projekt
              </h2>

              <p className="max-w-prose whitespace-pre-wrap text-base leading-8 text-muted-foreground">
                {a.beschreibung}
              </p>
            </section>

            <section className="order-3 min-w-0 border-t px-1 pt-6 lg:col-start-1 lg:row-start-3">
              <h2 className="mb-5 text-xl font-semibold">
                Auf einen Blick
              </h2>

              <dl className="grid gap-5 text-sm sm:grid-cols-2">
                {[
                  ['Projektstand', projektstaende[a.projektstand]],
                  [
                    'Arbeitsweisen',
                    a.arbeitsweisen
                        .map((value) => arbeitsweisen[value])
                        .join(', '),
                  ],
                  ['Standort', a.standort ?? 'Nicht angegeben'],
                  ['Veröffentlicht', datum(a.erstelltAm)],
                ].map(([label, value]) => (
                    <div key={label}>
                      <dt className="mb-1 text-muted-foreground">
                        {label}
                      </dt>

                      <dd>{value}</dd>
                    </div>
                ))}
              </dl>

              {safeLink(a.projektlink) && (
                  <a
                      className="link mt-6 inline-flex items-center gap-2 text-sm"
                      href={safeLink(a.projektlink)}
                      target="_blank"
                      rel="noopener noreferrer"
                  >
                    Projekt ansehen
                    <ArrowUpRight size={15} />
                  </a>
              )}
            </section>

          </article>
        </div>

        {/* Dialog zum Verfassen der ersten Nachricht. */}
        {me.data && !own && a.status === 'ACTIVE' && (
            <Dialog
                open={kontaktOffen}
                onOpenChange={(open) => {
                  if (!start.isPending) {
                    setKontaktOffen(open);
                  }
                }}
                title="Nachricht senden"
                description="Erzähl kurz, warum du dich für dieses Projekt interessierst."
            >
              <form
                  className="space-y-4"
                  onSubmit={(event) => {
                    event.preventDefault();

                    if (
                        inhalt.trim() &&
                        inhalt.trim().length <= 2000 &&
                        !start.isPending &&
                        !bereitsVorhanden
                    ) {
                      start.mutate(inhalt.trim());
                    }
                  }}
              >
                <label
                    htmlFor="ersteNachricht"
                    className="block text-sm font-medium"
                >
                  Deine Nachricht
                </label>

                <textarea
                    id="ersteNachricht"
                    rows={5}
                    maxLength={2000}
                    required
                    value={inhalt}
                    readOnly={start.isPending || bereitsVorhanden}
                    onChange={(event) => setInhalt(event.target.value)}
                    className="field w-full resize-y"
                    placeholder="Schreib deine erste Nachricht …"
                    aria-describedby="nachrichtZeichen"
                />

                <p
                    id="nachrichtZeichen"
                    className="text-xs text-muted-foreground"
                >
                  {inhalt.length}/2000 Zeichen
                </p>

                {start.isError && (
                    <p role="alert" className="text-sm text-destructive">
                      {start.error.message}
                    </p>
                )}

                {start.data && bereitsVorhanden ? (
                    <>
                      <p
                          role="status"
                          className="text-sm text-muted-foreground"
                      >
                        Die Unterhaltung besteht bereits.
                        Deine Nachricht wurde nicht erneut gesendet.
                      </p>

                      <Button asChild className="w-full">
                        <Link to={`/nachrichten/${start.data.id}`}>
                          Unterhaltung öffnen
                        </Link>
                      </Button>
                    </>
                ) : (
                    <Button
                        type="submit"
                        className="w-full"
                        disabled={
                            !inhalt.trim() ||
                            inhalt.trim().length > 2000 ||
                            start.isPending
                        }
                    >
                      {start.isPending ? 'Wird gesendet …' : 'Senden'}
                    </Button>
                )}
              </form>
            </Dialog>
        )}
      </>
  );
}