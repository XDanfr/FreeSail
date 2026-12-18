# Like bursts

Who is pushing an app up the charts. Likes come from anonymous TV accounts, which are free to make,
so the database limits each account (migration `20261217005000_like_limits.sql`):

| Limit | Error the TV turns into "slow down" |
|---|---|
| 10 likes a minute, 100 a day | `like_rate_limited` |
| The same app liked 3 times in a day (like, unlike, like…) | `like_churn` |
| An account less than 24 hours old: 10 different apps in total | `like_new_account_limit` |

The limits are constants at the top of `private.likes_guard()`; change them in a small new migration.
Every signed-in like is logged in `private.like_events` (kept 2 days), including likes that were
undone later, so the queries below also see churn.

How many anonymous sign-ins one IP may make is a Supabase Auth setting (rate limits); the plan
recommends 10 an hour. Together with the new-account cap, that bounds how far one IP can push an app.

## Apps with the most likes in the last hour, and how many came from new accounts

```sql
select a.name,
       count(*)                                                        as likes,
       count(distinct e.user_id)                                       as accounts,
       count(*) filter (where u.created_at > e.at - interval '24 hours') as from_new_accounts
from private.like_events e
join public.apps a on a.id = e.app_id
left join public.users u on u.id = e.user_id
where e.at > now() - interval '1 hour'
group by a.name
order by likes desc
limit 20;
```

A burst worth a look: many likes, mostly from new accounts, on one app.

## Accounts that hit the limits most today

```sql
select e.user_id, u.created_at as joined, count(*) as likes, count(distinct e.app_id) as apps
from private.like_events e
left join public.users u on u.id = e.user_id
where e.at > now() - interval '1 day'
group by e.user_id, u.created_at
order by likes desc
limit 20;
```

## Removing an account's likes

Deleting the likes lowers the counts (the counter triggers run on delete):

```sql
delete from public.likes where user_id = '<user id>';
```
