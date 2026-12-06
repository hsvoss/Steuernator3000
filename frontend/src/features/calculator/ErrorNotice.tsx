import type { ErrorMessage } from '../../api/errors';

export function ErrorNotice({ message }: { message: ErrorMessage }) {
  return (
    <div className="notice notice-error" role="alert">
      <p className="notice-title">{message.title}</p>
      {message.detail && <p>{message.detail}</p>}
      {message.hints && message.hints.length > 0 && (
        <ul>
          {message.hints.map((h) => (
            <li key={h}>{h}</li>
          ))}
        </ul>
      )}
    </div>
  );
}
