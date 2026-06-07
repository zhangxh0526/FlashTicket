INSERT INTO station (code, name)
VALUES
    ('SHA', '上海'),
    ('NJB', '南京'),
    ('HZD', '杭州');

INSERT INTO trip (trip_no, from_station_id, to_station_id, depart_at, arrive_at, sale_status)
SELECT
    'G1001',
    from_station.id,
    to_station.id,
    TIMESTAMP '2026-06-15 09:00:00',
    TIMESTAMP '2026-06-15 10:20:00',
    'ON_SALE'
FROM station from_station
CROSS JOIN station to_station
WHERE from_station.code = 'SHA'
  AND to_station.code = 'NJB';

INSERT INTO ticket_inventory (trip_id, total_quantity, available_quantity, version)
SELECT id, 100, 100, 0
FROM trip
WHERE trip_no = 'G1001';
