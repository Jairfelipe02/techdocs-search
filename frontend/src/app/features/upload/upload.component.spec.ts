import { TestBed } from '@angular/core/testing';
import { HttpErrorResponse } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';

import { DocumentsApiService } from '../../core/services/documents-api.service';
import { ToastService } from '../../core/services/toast.service';
import { UploadTrackerService } from '../../core/services/upload-tracker.service';
import { UploadComponent } from './upload.component';

describe('UploadComponent', () => {
  let api: { upload: jasmine.Spy };
  let tracker: { uploads: ReturnType<typeof import('@angular/core').signal>; track: jasmine.Spy; clearFinished: jasmine.Spy };
  let toast: ToastService;

  const eventWith = (...files: File[]): Event => {
    const input = document.createElement('input');
    Object.defineProperty(input, 'files', { value: files });
    return { target: input } as unknown as Event;
  };
  const fileOf = (name: string, size = 10): File => new File([new Uint8Array(size)], name);

  const create = () => {
    const fixture = TestBed.createComponent(UploadComponent);
    fixture.detectChanges();
    return fixture;
  };

  const fillForm = (component: UploadComponent) =>
    component['form'].setValue({ author: 'Ana', category: 'Arq', tags: 'api, guia ,', version: '1.0.0' });

  beforeEach(async () => {
    const { signal } = await import('@angular/core');
    api = { upload: jasmine.createSpy('upload').and.returnValue(of({ id: 'doc-1', status: 'PROCESANDO' })) };
    tracker = { uploads: signal([]), track: jasmine.createSpy('track'), clearFinished: jasmine.createSpy('clearFinished') };
    TestBed.configureTestingModule({
      imports: [UploadComponent],
      providers: [
        provideRouter([]),
        { provide: DocumentsApiService, useValue: api },
        { provide: UploadTrackerService, useValue: tracker },
      ],
    });
    toast = TestBed.inject(ToastService);
  });

  it('acepta archivos válidos y propone el título a partir del nombre', () => {
    const component = create().componentInstance;

    component['onFilesSelected'](eventWith(fileOf('guia_de-arquitectura.md'), fileOf('manual.pdf')));

    expect(component['items']().map((i) => i.title)).toEqual(['guia de arquitectura', 'manual']);
    expect(component['canSubmit']()).toBe(true);
  });

  it('rechaza formatos no soportados y archivos demasiado grandes con aviso', () => {
    const component = create().componentInstance;

    component['onFilesSelected'](eventWith(fileOf('virus.exe'), fileOf('enorme.txt', 10 * 1024 * 1024 + 1), fileOf('sin-ext')));

    expect(component['items']()).toEqual([]);
    expect(toast.toasts().length).toBe(3);
  });

  it('permite editar el título y quitar archivos', () => {
    const component = create().componentInstance;
    component['onFilesSelected'](eventWith(fileOf('a.txt'), fileOf('b.txt')));

    const input = document.createElement('input');
    input.value = 'Nuevo título';
    component['updateTitle'](0, { target: input } as unknown as Event);
    component['removeItem'](1);

    expect(component['items']().map((i) => i.title)).toEqual(['Nuevo título']);
  });

  it('no permite enviar con un título vacío', () => {
    const component = create().componentInstance;
    component['onFilesSelected'](eventWith(fileOf('a.txt')));
    const input = document.createElement('input');
    input.value = '   ';

    component['updateTitle'](0, { target: input } as unknown as Event);

    expect(component['canSubmit']()).toBe(false);
  });

  it('no envía si el formulario es inválido', () => {
    const component = create().componentInstance;
    component['onFilesSelected'](eventWith(fileOf('a.txt')));

    component['submit']();

    expect(api.upload).not.toHaveBeenCalled();
    expect(component['form'].touched).toBe(true);
  });

  it('envía cada archivo con metadatos normalizados y registra el seguimiento', () => {
    const component = create().componentInstance;
    fillForm(component);
    component['onFilesSelected'](eventWith(fileOf('a.txt')));

    component['submit']();

    expect(api.upload.calls.mostRecent().args[1]).toEqual({
      title: 'a',
      author: 'Ana',
      category: 'Arq',
      tags: ['api', 'guia'],
      version: '1.0.0',
    });
    expect(tracker.track).toHaveBeenCalledWith('doc-1', 'a');
    expect(component['items']()).toEqual([]);
    expect(component['submitting']()).toBe(false);
  });

  it('conserva el archivo fallido y muestra el error del backend', () => {
    api.upload.and.returnValue(throwError(() => new HttpErrorResponse({ status: 400, error: { detail: 'Formato no soportado' } })));
    const component = create().componentInstance;
    fillForm(component);
    component['onFilesSelected'](eventWith(fileOf('a.txt')));

    component['submit']();

    expect(tracker.track).not.toHaveBeenCalled();
    expect(component['items']().length).toBe(1);
    expect(toast.toasts()[0].message).toContain('Formato no soportado');
  });
});
