import { useState, type FormEvent } from 'react';
import { useAddMember } from '../../api/hooks';
import { ErrorText } from '../../components/ErrorText';

export function AddMemberForm({ groupId }: { groupId: number }) {
  const [email, setEmail] = useState('');
  const [open, setOpen] = useState(false);
  const addMember = useAddMember(groupId);

  function handleSubmit(e: FormEvent) {
    e.preventDefault();
    addMember.mutate(
      { email },
      {
        onSuccess: () => {
          setEmail('');
          setOpen(false);
        },
      },
    );
  }

  if (!open) {
    return (
      <button className="link-button" onClick={() => setOpen(true)}>
        + Add member
      </button>
    );
  }

  return (
    <form onSubmit={handleSubmit} className="row" style={{ marginTop: 8 }}>
      <input
        type="email"
        placeholder="roommate@example.com"
        value={email}
        onChange={(e) => setEmail(e.target.value)}
        required
        autoFocus
      />
      <button className="btn btn-small" type="submit" disabled={addMember.isPending}>
        Add
      </button>
      <ErrorText error={addMember.error} />
    </form>
  );
}
