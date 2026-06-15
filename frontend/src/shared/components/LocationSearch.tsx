import { useEffect, useId, useRef, useState } from "react";
import { type Place, formatPlaceLabel, searchPlaces } from "@/shared/data/places";

interface Props {
  label: string;
  value: Place;
  onChange: (place: Place) => void;
  variant: "pickup" | "dest";
  disabled?: boolean;
}

export function LocationSearch({ label, value, onChange, variant, disabled }: Props) {
  const listId = useId();
  const rootRef = useRef<HTMLDivElement>(null);
  const [query, setQuery] = useState("");
  const [open, setOpen] = useState(false);
  const [results, setResults] = useState<Place[]>(searchPlaces(""));

  useEffect(() => {
    setResults(searchPlaces(query));
  }, [query]);

  useEffect(() => {
    function onDocClick(e: MouseEvent) {
      if (!rootRef.current?.contains(e.target as Node)) {
        setOpen(false);
      }
    }
    document.addEventListener("mousedown", onDocClick);
    return () => document.removeEventListener("mousedown", onDocClick);
  }, []);

  function select(place: Place) {
    onChange(place);
    setQuery("");
    setOpen(false);
  }

  return (
    <div
      ref={rootRef}
      className={`qr-search qr-search-${variant}${open ? " qr-search-open" : ""}`}
    >
      <label className="qr-search-label" htmlFor={listId}>
        <span className={`qr-search-dot ${variant}`} aria-hidden />
        {label}
      </label>
      <div className="qr-search-field">
        <span className="qr-search-icon" aria-hidden>
          ⌕
        </span>
        <input
          id={listId}
          type="search"
          className="qr-search-input"
          placeholder={formatPlaceLabel(value)}
          value={open ? query : value.name}
          disabled={disabled}
          onFocus={() => {
            setOpen(true);
            setQuery("");
          }}
          onChange={(e) => {
            setQuery(e.target.value);
            setOpen(true);
          }}
          autoComplete="off"
          role="combobox"
          aria-expanded={open}
          aria-controls={`${listId}-list`}
        />
      </div>
      {open && !disabled && (
        <ul id={`${listId}-list`} className="qr-search-results" role="listbox">
          {results.length === 0 ? (
            <li className="qr-search-empty">No places found</li>
          ) : (
            results.map((place) => (
              <li key={place.id}>
                <button
                  type="button"
                  className={`qr-search-option${place.id === value.id ? " selected" : ""}`}
                  role="option"
                  aria-selected={place.id === value.id}
                  onClick={() => select(place)}
                >
                  <strong>{place.name}</strong>
                  <span>{place.area}</span>
                </button>
              </li>
            ))
          )}
        </ul>
      )}
    </div>
  );
}
