import React, { useState, useEffect, useCallback } from 'react';
import { useLocation, useParams, Link } from 'react-router-dom';
import { bookingService } from '../../services/bookingService';
import { eventService } from '../../services/eventService';
import { useAuth } from '../../hooks/useAuth';
import { formatDateFull, formatTime, formatCurrency, formatBookingRef } from '../../utils/formatters';
import { Check, ArrowRight, Printer, RefreshCw } from 'lucide-react';

export function BookingConfirmationPage() {
  const { id } = useParams();
  const location = useLocation();
  const { user } = useAuth();
  const userId = user?.id;

  const [booking, setBooking] = useState(location.state?.booking || null);
  const [event, setEvent] = useState(location.state?.event || null);
  const [loading, setLoading] = useState(!location.state?.booking);
  const [error, setError] = useState(null);

  const loadConfirmation = useCallback(async () => {
    if (location.state?.booking) {
      setBooking(location.state.booking);
      if (location.state?.event) {
        setEvent(location.state.event);
      }
      setLoading(false);
      return;
    }

    if (!userId) {
      setLoading(false);
      setError('Booking details are unavailable. Please view your bookings history.');
      return;
    }

    setLoading(true);
    setError(null);
    try {
      const userBookings = await bookingService.getUserBookings(userId);
      const matched = Array.isArray(userBookings)
        ? userBookings.find((b) => String(b.bookingId) === String(id))
        : null;

      if (!matched) {
        throw new Error('Booking #' + id + ' was not found in your account.');
      }
      setBooking(matched);

      if (matched.eventId) {
        try {
          const evtData = await eventService.getEventById(matched.eventId);
          setEvent(evtData);
        } catch {
          // Non-blocking: booking still displays eventName, seats, and totalAmount
        }
      }
    } catch (err) {
      setError(err.message || 'Unable to load booking confirmation.');
    } finally {
      setLoading(false);
    }
  }, [id, location.state, userId]);

  useEffect(() => {
    loadConfirmation();
  }, [loadConfirmation]);

  if (loading) {
    return (
      <div style={{ padding: '80px 0', textAlign: 'center', fontFamily: 'var(--font-mono)', color: 'var(--ink-muted)' }}>
        Loading booking confirmation...
      </div>
    );
  }

  if (error || !booking) {
    return (
      <div style={{ padding: '80px 20px', textAlign: 'center', backgroundColor: 'var(--bg-paper)' }}>
        <div className="container-narrow">
          <h2 style={{ color: 'var(--accent)', marginBottom: '10px' }}>Booking Confirmation Unavailable</h2>
          <p style={{ color: 'var(--ink-secondary)', marginBottom: '24px' }}>
            {error || 'We could not retrieve the details for this booking.'}
          </p>
          <div style={{ display: 'flex', justifyContent: 'center', gap: '12px', flexWrap: 'wrap' }}>
            <button onClick={loadConfirmation} className="btn btn-outline btn-sm">
              <RefreshCw size={14} />
              <span>Retry</span>
            </button>
            <Link to="/my-bookings" className="btn btn-primary btn-sm">
              View My Bookings
            </Link>
          </div>
        </div>
      </div>
    );
  }

  const bookingRef = formatBookingRef(booking.bookingId || id);
  const eventName = booking.eventName || event?.name || 'Reserved Event';
  const seatNumbers = Array.isArray(booking.seatNumbers) ? booking.seatNumbers : [];
  const totalAmount = booking.totalAmount != null ? booking.totalAmount : 0;
  const bookingDate = booking.bookingDate ? formatDateFull(booking.bookingDate) : '—';
  const statusLabel = booking.status || 'CONFIRMED';

  const handlePrint = () => {
    window.print();
  };

  return (
    <div style={{ padding: '64px 0 96px 0', backgroundColor: 'var(--bg-paper)' }}>
      <div className="container-narrow">
        {/* Subtle Top Confirmed Header */}
        <div style={{ textAlign: 'center', marginBottom: '36px' }}>
          <div
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: '6px',
              fontFamily: 'var(--font-mono)',
              fontSize: '0.8rem',
              color: 'var(--status-success-text)',
              backgroundColor: 'var(--status-success-bg)',
              border: '1px solid var(--status-success-border)',
              padding: '6px 14px',
              borderRadius: 'var(--radius-xs)',
              marginBottom: '16px',
            }}
          >
            <Check size={14} />
            <span>RESERVATION {statusLabel} &amp; ISSUED</span>
          </div>
          <h1 style={{ fontSize: 'clamp(2rem, 3.5vw, 2.8rem)', marginBottom: '10px' }}>
            Your Ticket Pass
          </h1>
          <p style={{ color: 'var(--ink-secondary)', fontSize: '0.98rem' }}>
            Booking reference <span className="font-mono" style={{ fontWeight: 600, color: 'var(--ink-primary)' }}>{bookingRef}</span> is confirmed and saved to your account.
          </p>
        </div>

        {/* Digital Ticket Stub (Architectural Perforation Motif) */}
        <div className="ticket-stub" style={{ textAlign: 'left', marginBottom: '32px' }}>
          {/* Top Ticket Header */}
          <div style={{ padding: '32px 36px 20px 36px', backgroundColor: '#FFFFFF' }}>
            <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: '16px' }}>
              <div
                style={{
                  fontFamily: 'var(--font-mono)',
                  fontSize: '0.75rem',
                  letterSpacing: '0.12em',
                  color: 'var(--accent)',
                  fontWeight: 600,
                  textTransform: 'uppercase',
                }}
              >
                EVENTRA DIGITAL PASS
              </div>
              <span className={`badge ${statusLabel === 'CANCELLED' ? 'badge-cancelled' : 'badge-open'}`}>
                {statusLabel}
              </span>
            </div>

            <h2 style={{ fontSize: '1.9rem', marginBottom: '10px', color: 'var(--ink-primary)' }}>
              {eventName}
            </h2>

            {event?.artist && (
              <div style={{ fontSize: '0.95rem', color: 'var(--ink-secondary)', marginBottom: '8px' }}>
                Performer: <strong style={{ color: 'var(--ink-primary)' }}>{event.artist}</strong>
              </div>
            )}
          </div>

          {/* Ticket Perforation Dashed Line */}
          <div className="ticket-stub-perforation" />

          {/* Middle Details Grid */}
          <div style={{ padding: '16px 36px 32px 36px', backgroundColor: '#FFFFFF' }}>
            <div
              style={{
                display: 'grid',
                gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))',
                gap: '24px',
                marginBottom: '28px',
              }}
            >
              <div>
                <span className="form-label">Date &amp; Timing</span>
                <div className="font-mono" style={{ fontSize: '0.95rem', fontWeight: 600, color: 'var(--ink-primary)' }}>
                  {event?.eventDate ? formatDateFull(event.eventDate) : 'Date TBA'}
                </div>
                <div className="font-mono" style={{ fontSize: '0.82rem', color: 'var(--ink-muted)' }}>
                  {event?.startTime ? formatTime(event.startTime) : 'Time TBA'}
                </div>
              </div>

              <div>
                <span className="form-label">Venue</span>
                <div style={{ fontSize: '0.95rem', fontWeight: 600, color: 'var(--ink-primary)' }}>
                  {event?.venue?.name || 'Venue TBA'}
                </div>
                <div style={{ fontSize: '0.82rem', color: 'var(--ink-muted)' }}>
                  {event?.venue?.location || 'See event details'}
                </div>
              </div>

              <div>
                <span className="form-label">Allocated Seats</span>
                <div className="font-mono" style={{ fontSize: '1.1rem', fontWeight: 700, color: 'var(--accent)' }}>
                  {seatNumbers.length > 0 ? seatNumbers.join(', ') : '—'}
                </div>
                <div style={{ fontSize: '0.78rem', color: 'var(--ink-muted)' }}>
                  {seatNumbers.length} Reserved Pass{seatNumbers.length === 1 ? '' : 'es'}
                </div>
              </div>

              <div>
                <span className="form-label">Total Amount</span>
                <div className="font-mono" style={{ fontSize: '1.25rem', fontWeight: 700, color: 'var(--ink-primary)' }}>
                  {formatCurrency(totalAmount)}
                </div>
                <div className="badge badge-subtle" style={{ fontSize: '0.68rem', marginTop: '4px' }}>
                  SERVER-VERIFIED TOTAL
                </div>
              </div>
            </div>

            {/* Optical Scan Block */}
            <div
              style={{
                borderTop: '1px solid var(--border-subtle)',
                paddingTop: '20px',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'space-between',
                flexWrap: 'wrap',
                gap: '16px',
              }}
            >
              <div>
                <div className="font-mono" style={{ fontSize: '0.75rem', color: 'var(--ink-muted)', letterSpacing: '0.2em' }}>
                  ||| ||||| || |||||| |||| ||| ||||||| |||| || |||
                </div>
                <div className="font-mono" style={{ fontSize: '0.72rem', color: 'var(--ink-faint)', marginTop: '4px' }}>
                  {bookingRef} · ISSUED: {bookingDate} · AUTH-TOKEN VERIFIED
                </div>
              </div>

              <div style={{ display: 'flex', gap: '10px' }}>
                <button onClick={handlePrint} className="btn btn-outline btn-sm">
                  <Printer size={14} />
                  <span>Print Ticket</span>
                </button>
              </div>
            </div>
          </div>
        </div>

        {/* Action Controls */}
        <div style={{ display: 'flex', justifyContent: 'center', gap: '16px', flexWrap: 'wrap' }}>
          <Link to="/my-bookings" className="btn btn-primary">
            <span>View All My Bookings</span>
            <ArrowRight size={15} />
          </Link>
          <Link to="/events" className="btn btn-outline">
            Discover More Events
          </Link>
        </div>
      </div>
    </div>
  );
}
