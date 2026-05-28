import { FormEvent, useEffect, useState } from 'react';
import axios from 'axios';
import { getMyProfile, updateMyProfile } from '../api/users';
import { extractErrorMessage } from '../api/client';
import { useToast } from '../components/Toast';
import { useAuth } from '../auth/useAuth';
import { Button } from '../components/ui/Button';
import { Input } from '../components/ui/Input';
import { Label } from '../components/ui/Label';
import { Card } from '../components/ui/Card';
import type { UserProfile } from '../types';

interface FormState {
  firstName: string;
  lastName: string;
  phone: string;
  addressLine: string;
  city: string;
  country: string;
}

const EMPTY_FORM: FormState = {
  firstName: '',
  lastName: '',
  phone: '',
  addressLine: '',
  city: '',
  country: '',
};

function toForm(p: UserProfile | null): FormState {
  if (!p) return EMPTY_FORM;
  return {
    firstName: p.firstName ?? '',
    lastName: p.lastName ?? '',
    phone: p.phone ?? '',
    addressLine: p.addressLine ?? '',
    city: p.city ?? '',
    country: p.country ?? '',
  };
}

export function ProfilePage(): JSX.Element {
  const { user } = useAuth();
  const toast = useToast();
  const [profile, setProfile] = useState<UserProfile | null>(null);
  const [form, setForm] = useState<FormState>(EMPTY_FORM);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [firstTime, setFirstTime] = useState(false);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    setError(null);
    getMyProfile()
      .then((p) => {
        if (cancelled) return;
        setProfile(p);
        setForm(toForm(p));
        setFirstTime(false);
      })
      .catch((err) => {
        if (cancelled) return;
        if (axios.isAxiosError(err) && err.response?.status === 404) {
          // First-time user: profile doesn't exist yet, start with blank form.
          setProfile(null);
          setForm(EMPTY_FORM);
          setFirstTime(true);
        } else {
          setError(extractErrorMessage(err, 'Could not load profile'));
        }
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  const handleChange =
    (key: keyof FormState) =>
    (e: React.ChangeEvent<HTMLInputElement>): void => {
      setForm((prev) => ({ ...prev, [key]: e.target.value }));
    };

  const handleSubmit = async (e: FormEvent<HTMLFormElement>): Promise<void> => {
    e.preventDefault();
    setSubmitting(true);
    try {
      // Only send fields the user actually filled in (trim empties to undefined).
      const payload = Object.fromEntries(
        Object.entries(form).map(([k, v]) => [k, v.trim() === '' ? undefined : v.trim()]),
      );
      const updated = await updateMyProfile(payload);
      setProfile(updated);
      setForm(toForm(updated));
      setFirstTime(false);
      toast.success('Profile saved');
    } catch (err) {
      toast.error(extractErrorMessage(err, 'Could not save profile'));
    } finally {
      setSubmitting(false);
    }
  };

  if (loading) return <p className="text-slate-500">Loading profile...</p>;

  return (
    <div className="mx-auto max-w-2xl space-y-4">
      <h1 className="text-2xl font-bold text-slate-900">Your profile</h1>
      {user && (
        <p className="text-sm text-slate-500">
          Signed in as <span className="font-medium text-slate-700">{user.email}</span>
        </p>
      )}

      {error && (
        <div className="rounded-md border border-red-200 bg-red-50 p-4 text-sm text-red-800">
          {error}
        </div>
      )}

      {firstTime && (
        <div className="rounded-md border border-amber-200 bg-amber-50 p-4 text-sm text-amber-800">
          You haven&rsquo;t set up your profile yet. Fill in the details below and save to create it.
        </div>
      )}

      <Card>
        <form onSubmit={handleSubmit} className="space-y-4">
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div>
              <Label htmlFor="firstName">First name</Label>
              <Input id="firstName" value={form.firstName} onChange={handleChange('firstName')} />
            </div>
            <div>
              <Label htmlFor="lastName">Last name</Label>
              <Input id="lastName" value={form.lastName} onChange={handleChange('lastName')} />
            </div>
          </div>
          <div>
            <Label htmlFor="phone">Phone</Label>
            <Input id="phone" value={form.phone} onChange={handleChange('phone')} />
          </div>
          <div>
            <Label htmlFor="addressLine">Address</Label>
            <Input
              id="addressLine"
              value={form.addressLine}
              onChange={handleChange('addressLine')}
            />
          </div>
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <div>
              <Label htmlFor="city">City</Label>
              <Input id="city" value={form.city} onChange={handleChange('city')} />
            </div>
            <div>
              <Label htmlFor="country">Country</Label>
              <Input id="country" value={form.country} onChange={handleChange('country')} />
            </div>
          </div>
          <div className="flex justify-end">
            <Button type="submit" disabled={submitting}>
              {submitting ? 'Saving...' : 'Save profile'}
            </Button>
          </div>
        </form>
      </Card>

      {profile && (
        <p className="text-xs text-slate-400">
          Last updated {new Date(profile.updatedAt).toLocaleString()}
        </p>
      )}
    </div>
  );
}
