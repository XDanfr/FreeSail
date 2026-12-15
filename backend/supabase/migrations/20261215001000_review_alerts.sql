-- Push alert (ntfy.sh) when a submission lands in the review queue.
--
-- The topic name is the only secret: whoever knows it can read the alerts.
-- It lives in Vault as freesail_ntfy_topic, not here. Until it's added, this
-- does nothing. Subscribe to it in the ntfy app.
--
-- The alert is sent with pg_net, so it goes out only if the transaction
-- commits, and a failure to send never blocks a submission.

create function private.alert_review_queue()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
  topic text;
  app   record;
begin
  select decrypted_secret into topic from vault.decrypted_secrets where name = 'freesail_ntfy_topic';
  if topic is null then
    return null;
  end if;

  select a.name, a.package_name into app from public.apps a where a.id = new.app_id;

  perform net.http_post(
    url := 'https://ntfy.sh',
    headers := jsonb_build_object('content-type', 'application/json'),
    body := jsonb_build_object(
      'topic', topic,
      'title', 'FreeSail: ' || case new.kind
          when 'new_app' then 'new app' when 'update' then 'app update'
          else 'modified version' end || ' in review',
      'message', format('%s (%s)', coalesce(app.name, '?'), coalesce(app.package_name, '?'))
        || case when cardinality(new.review_reasons) > 0
             then E'\n' || array_to_string(new.review_reasons, ', ') else '' end,
      'tags', jsonb_build_array('inbox_tray')
    ),
    timeout_milliseconds := 10000
  );
  return null;
exception when others then
  raise warning 'review alert not sent: %', sqlerrm;
  return null;
end;
$$;

revoke execute on function private.alert_review_queue() from public, anon, authenticated;

create trigger posts_alert_review_queue_insert
after insert on public.posts
for each row
when (new.status = 'review')
execute function private.alert_review_queue();

-- An update fires it only when the post moves into review.
create trigger posts_alert_review_queue_update
after update of status on public.posts
for each row
when (new.status = 'review' and old.status is distinct from 'review')
execute function private.alert_review_queue();
