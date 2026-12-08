import { useEffect, useState } from 'react';
import { api } from '../api.js';

/** The QR comes from a protected endpoint, so it is fetched with the bearer token and shown from a blob. */
export default function QrImage({ bookingId }) {
  const [src, setSrc] = useState(null);
  useEffect(() => {
    let url;
    let live = true;
    api.blob(`/bookings/${bookingId}/qr`).then((blob) => {
      if (live) {
        url = URL.createObjectURL(blob);
        setSrc(url);
      }
    }).catch(() => {});
    return () => {
      live = false;
      if (url) URL.revokeObjectURL(url);
    };
  }, [bookingId]);
  return src ? <img className="qr" src={src} alt="Ticket QR code" width="132" height="132" /> : <div className="qr placeholder" />;
}
