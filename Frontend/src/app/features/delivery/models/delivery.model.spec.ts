import { Delivery, DeliveryStatus, nextStatuses } from './delivery.model';

const next = (status: DeliveryStatus, attempts = 0) =>
  nextStatuses({ status, attempts } as Delivery).map((s) => s.status);

describe('nextStatuses', () => {
  it('suit DeliveryStateMachine', () => {
    expect(next('ASSIGNED')).toEqual(['PICKED_UP', 'CANCELLED']);
    expect(next('IN_TRANSIT')).toEqual(['DELIVERED', 'FAILED']);
    expect(next('DELIVERED')).toEqual([]);
  });

  it('impose le retour au vendeur après 3 tentatives', () => {
    expect(next('FAILED', 2)).toEqual(['ASSIGNED', 'RETURNED']);
    expect(next('FAILED', 3)).toEqual(['RETURNED']);
  });
});
