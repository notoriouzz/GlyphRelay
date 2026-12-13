"""Writes the English and Dutch string resources from one table, so both always have the same keys.

Run from the project root: python tools/strings.py
"""
import pathlib

# (name, English, Dutch)
STRINGS = [
    ("app_name", "GlyphRelay", None),
    ("active", "Active", "Actief"),
    ("inactive", "Inactive", "Inactief"),
    ("state_permission", "Accessibility permission required", "Toegankelijkheidstoegang vereist"),
    ("state_waiting", "Waiting for Android to connect", "Wacht op verbinding met Android"),
    ("expansion_state_off", "Expansion is switched off", "Tekstvervanging staat uit"),
    ("state_no_rule", "Add a rule to begin", "Voeg een regel toe om te beginnen"),
    ("open_settings", "Open accessibility settings", "Toegankelijkheidsinstellingen openen"),
    ("trigger", "Shortcut", "Afkorting"),
    ("replacement", "Replacement", "Vervanging"),
    ("trigger_help", "Type this, then a space.", "Typ dit en daarna een spatie."),
    ("replacement_help", "A word or short text on one line.", "Een woord of korte tekst op één regel."),
    ("trigger_whitespace", "A shortcut cannot contain spaces.", "Een afkorting mag geen spaties bevatten."),
    ("trigger_too_long", "Use at most 64 characters.", "Gebruik maximaal 64 tekens."),
    ("replacement_too_long", "Use at most 1000 characters.", "Gebruik maximaal 1000 tekens."),
    ("note_too_long", "Use at most 500 characters.", "Gebruik maximaal 500 tekens."),
    ("conflict", "Already used: %1$s → %2$s", "Al in gebruik: %1$s → %2$s"),
    ("keep_space", "Keep the space", "Spatie behouden"),
    ("keep_space_help", "Leaves the space you typed after the replacement.", "Laat de getypte spatie staan na de vervanging."),
    ("case_sensitive", "Match capitals exactly", "Hoofdletters exact vergelijken"),
    ("case_sensitive_help", "When off, Mail1 and mail1 both work.", "Als dit uit staat, werken Mail1 en mail1 allebei."),
    ("rule_enabled", "Rule is on", "Regel staat aan"),
    ("rule_disabled", "Off", "Uit"),
    ("group", "Group", "Groep"),
    ("no_group", "All (no group)", "Alles (geen groep)"),
    ("where", "Where it works", "Waar het werkt"),
    ("all_apps", "All apps", "Alle apps"),
    ("selected_apps", "Selected apps only", "Alleen gekozen apps"),
    ("choose_apps", "Choose apps", "Apps kiezen"),
    ("no_apps", "Choose at least one app.", "Kies minstens één app."),
    ("search_apps", "Search apps", "Apps zoeken"),
    ("note", "Note", "Notitie"),
    ("note_help", "Only for you. Never inserted.", "Alleen voor jezelf. Wordt nooit ingevoegd."),
    ("new_rule", "New rule", "Nieuwe regel"),
    ("edit_rule", "Edit rule", "Regel bewerken"),
    ("save", "Save", "Opslaan"),
    ("cancel", "Cancel", "Annuleren"),
    ("back", "Back", "Terug"),
    ("discard_title", "Discard changes?", "Wijzigingen weggooien?"),
    ("discard_text", "Your changes have not been saved.", "Je wijzigingen zijn niet opgeslagen."),
    ("discard", "Discard", "Weggooien"),
    ("edit", "Edit", "Bewerken"),
    ("duplicate", "Duplicate", "Dupliceren"),
    ("copy_replacement", "Copy replacement", "Vervanging kopiëren"),
    ("move", "Move", "Verplaatsen"),
    ("move_to_group", "Move to group", "Verplaatsen naar groep"),
    ("enable", "Turn on", "Aanzetten"),
    ("disable", "Turn off", "Uitzetten"),
    ("delete", "Delete", "Verwijderen"),
    ("undo", "Undo", "Ongedaan maken"),
    ("select", "Select", "Selecteren"),
    ("cancel_selection", "Cancel selection", "Selectie annuleren"),
    ("more_actions", "More actions", "Meer acties"),
    ("options_for", "Options for %1$s", "Opties voor %1$s"),
    ("search", "Search rules", "Regels zoeken"),
    ("clear_search", "Clear search", "Zoekopdracht wissen"),
    ("no_results", "No rules found.", "Geen regels gevonden."),
    ("empty_list", "No rules here yet.", "Hier staan nog geen regels."),
    ("sort", "Sort", "Sorteren"),
    ("sort_alphabetical", "Alphabetical", "Alfabetisch"),
    ("sort_modified", "Last changed", "Laatst gewijzigd"),
    ("sort_manual", "Own order", "Eigen volgorde"),
    ("move_up", "Move up", "Omhoog verplaatsen"),
    ("move_down", "Move down", "Omlaag verplaatsen"),
    ("all", "All", "Alles"),
    ("add_group", "Add group", "Groep toevoegen"),
    ("rename_group", "Rename group", "Groep hernoemen"),
    ("rename", "Rename", "Hernoemen"),
    ("group_name", "Group name", "Groepsnaam"),
    ("group_options", "Group options", "Groepsopties"),
    ("move_left", "Move left", "Naar links"),
    ("move_right", "Move right", "Naar rechts"),
    ("group_empty", "Enter a name.", "Vul een naam in."),
    ("group_too_long", "Use at most 30 characters.", "Gebruik maximaal 30 tekens."),
    ("group_reserved", "This name is reserved.", "Deze naam is gereserveerd."),
    ("group_duplicate", "This group already exists.", "Deze groep bestaat al."),
    ("delete_group_title", "Delete “%1$s”?", "“%1$s” verwijderen?"),
    ("delete_group_text", "Its rules are kept and stay visible under All.", "De regels blijven bewaard en staan onder Alles."),
    ("service_description",
     "Replaces shortcuts you save in the text field you are typing in. Your keyboard stays active and what you type is never saved.",
     "Vervangt opgeslagen afkortingen in het tekstveld waarin je typt. Je toetsenbord blijft actief en wat je typt wordt nooit opgeslagen."),
]

# (name, (English one, English other), (Dutch one, Dutch other))
PLURALS = [
    ("rule_count", ("%d rule", "%d rules"), ("%d regel", "%d regels")),
    ("selected_count", ("%d selected", "%d selected"), ("%d geselecteerd", "%d geselecteerd")),
    ("app_count", ("%d app", "%d apps"), ("%d app", "%d apps")),
    ("rules_deleted", ("%d rule deleted", "%d rules deleted"), ("%d regel verwijderd", "%d regels verwijderd")),
    ("rules_conflict",
     ("%d rule stays off: its shortcut is already in use", "%d rules stay off: their shortcuts are already in use"),
     ("%d regel blijft uit: de afkorting is al in gebruik", "%d regels blijven uit: de afkortingen zijn al in gebruik")),
]


def escape(text):
    text = text.replace("\\", "\\\\").replace("&", "&amp;").replace("<", "&lt;").replace("'", "\\'").replace('"', '\\"')
    return text.replace("\n", "\\n")


def render(language):
    lines = ['<?xml version="1.0" encoding="utf-8"?>', "<!-- Generated by tools/strings.py. Edit the table there. -->", "<resources>"]
    for name, *texts in STRINGS:
        fixed = texts[1] is None
        if fixed and language:
            continue
        mark = ' translatable="false"' if fixed else ""
        lines.append(f'    <string name="{name}"{mark}>{escape(texts[language])}</string>')
    for name, *forms in PLURALS:
        one, other = forms[language]
        lines += [f'    <plurals name="{name}">', f'        <item quantity="one">{escape(one)}</item>',
                  f'        <item quantity="other">{escape(other)}</item>', "    </plurals>"]
    return "\n".join(lines + ["</resources>", ""])


if __name__ == "__main__":
    names = [row[0] for row in STRINGS + PLURALS]
    assert len(names) == len(set(names)), "duplicate string name"
    res = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/res"
    for language, folder in enumerate(("values", "values-nl")):
        (res / folder / "strings.xml").write_text(render(language), encoding="utf-8", newline="\n")
