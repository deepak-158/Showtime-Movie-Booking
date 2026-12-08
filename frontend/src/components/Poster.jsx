import { hueFor } from '../util.js';

/** Typographic poster: when a movie has no image, its title becomes the artwork. */
export default function Poster({ movie, size = 'md' }) {
  if (movie.posterUrl) {
    return <img className={`poster ${size}`} src={movie.posterUrl} alt={`${movie.title} poster`} />;
  }
  const hue = hueFor(movie.title);
  return (
    <div
      className={`poster ${size}`}
      style={{ background: `linear-gradient(160deg, hsl(${hue} 55% 34%), hsl(${(hue + 50) % 360} 60% 16%))` }}
      role="img"
      aria-label={`${movie.title} poster`}
    >
      <span>{movie.title}</span>
    </div>
  );
}
