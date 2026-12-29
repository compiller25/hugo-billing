-- Run once in a TEST database via psql as the table owner.
\set ON_ERROR_STOP on
BEGIN;
CREATE ROLE hugo_radius LOGIN;
CREATE VIEW public.hugo_radius_trial AS
SELECT upper(s.mac) AS mac,
       floor(extract(epoch FROM (s.ends_at - now())))::bigint AS seconds_left
FROM public.sessions s JOIN public.orders o ON o.id = s.order_id
JOIN public.vouchers v ON v.used_by_order_id = o.id
WHERE o.hali = 'paid' AND o.njia = 'vocha' AND v.hali = 'used'
  AND s.starts_at <= now() AND s.ends_at > now()
  AND upper(o.mac) = upper(s.mac) AND o.simu = s.simu
  AND o.id = :'trial_order'::integer;
GRANT USAGE ON SCHEMA public TO hugo_radius;
GRANT SELECT ON public.hugo_radius_trial TO hugo_radius;
COMMIT;
\password hugo_radius
