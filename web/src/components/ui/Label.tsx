import { LabelHTMLAttributes } from 'react';
import clsx from 'clsx';

type LabelProps = LabelHTMLAttributes<HTMLLabelElement>;

export function Label({ className, ...rest }: LabelProps): JSX.Element {
  return (
    <label
      className={clsx('mb-1 block text-sm font-medium text-slate-700', className)}
      {...rest}
    />
  );
}
