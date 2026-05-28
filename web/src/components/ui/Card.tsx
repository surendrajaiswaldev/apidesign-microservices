import { HTMLAttributes } from 'react';
import clsx from 'clsx';

type CardProps = HTMLAttributes<HTMLDivElement>;

export function Card({ className, ...rest }: CardProps): JSX.Element {
  return (
    <div
      className={clsx('rounded-lg bg-white p-4 shadow-sm', className)}
      {...rest}
    />
  );
}
